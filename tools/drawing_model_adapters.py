#!/usr/bin/env python3
"""Reference model adapters for the offline drawing-model comparison.

Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
SPDX-License-Identifier: MIT
"""

import importlib
import importlib.util
import sys
import types
from types import SimpleNamespace

import numpy as np
import torch
from PIL import Image
from torchvision import transforms
from transformers import (
    AutoTokenizer,
    CLIPImageProcessor,
    SiglipImageProcessor,
    SiglipModel,
)


def unit(values):
    return torch.nn.functional.normalize(values.float(), dim=-1)


def loading_contract(info):
    errors = {
        key: info.get(key, [])
        for key in ("missing_keys", "unexpected_keys", "mismatched_keys", "error_msgs")
    }
    if any(errors.values()):
        raise ValueError(f"Reference checkpoint did not load completely: {errors}")
    return errors


def load_compatibility_module(name, original, source):
    """Keep the small compatibility patch inspectable beside the cached reference."""
    generated = original.with_name(original.stem + "_compat.py")
    generated.write_text(source)
    spec = importlib.util.spec_from_file_location(name, generated)
    module = importlib.util.module_from_spec(spec)
    sys.modules[name] = module
    spec.loader.exec_module(module)
    return module


class ViTaminAdapter:
    def __init__(self, path):
        # Execute the reviewed, locally pinned model implementation with its relative imports.
        package = types.ModuleType("kritzelguess_vitamin")
        package.__path__ = [str(path)]
        sys.modules[package.__name__] = package
        # Python 3.11+ rejects the upstream dataclass's shared mutable config default.
        vitamin_source = (path / "vitamin.py").read_text()
        vitamin_source = vitamin_source.replace(
            "from dataclasses import dataclass, replace",
            "from dataclasses import dataclass, field, replace",
        ).replace(
            "conv_cfg: VitConvCfg = VitConvCfg()",
            "conv_cfg: VitConvCfg = field(default_factory=VitConvCfg)",
        )
        load_compatibility_module(
            package.__name__ + ".vitamin", path / "vitamin.py", vitamin_source
        )
        self.compatibility_patches = [
            "Use dataclass default_factory for VitConvCfg on Python 3.11+; defaults unchanged."
        ]
        config_module = importlib.import_module(package.__name__ + ".configuration_vitamin")
        model_module = importlib.import_module(package.__name__ + ".model")
        config = config_module.ViTaminConfig.from_pretrained(path, local_files_only=True)
        # Published weights use OpenCLIP's flat text keys; the HF wrapper expects text.*.
        self.model = model_module.ViTaminCLIP(config)
        state = torch.load(path / "pytorch_model.bin", map_location="cpu", weights_only=True)
        text_prefixes = ("transformer.", "ln_final.", "token_embedding.")
        state = {
            (
                "text." + key
                if key.startswith(text_prefixes)
                or key in ("positional_embedding", "text_projection")
                else key
            ): value
            for key, value in state.items()
        }
        loaded = self.model.load_state_dict(state, strict=True)
        self.model.eval()
        self.load_info = loading_contract(
            {"missing_keys": loaded.missing_keys, "unexpected_keys": loaded.unexpected_keys}
        )
        self.compatibility_patches.append(
            "Add text.* prefix to flat checkpoint text keys for the HF wrapper; all tensors load strictly."
        )
        self.processor = CLIPImageProcessor.from_pretrained(path, local_files_only=True)
        import open_clip

        self.tokenize = open_clip.tokenize
        self.default_template = "a photo of a {}"

    def images(self, images):
        return self.processor(images=images, return_tensors="pt")["pixel_values"]

    def encode_images(self, images):
        return unit(self.model.encode_image(images))

    def encode_texts(self, descriptions):
        return unit(self.model.encode_text(self.tokenize(descriptions)))

    def validate(self, image):
        text = self.tokenize(["a diagram", "a cat", "a dog"])
        output = self.model(image, text)
        image_features, text_features = (
            self.encode_images(image),
            unit(self.model.encode_text(text)),
        )
        return {
            "image_feature_error": float((image_features - output[0]).abs().max()),
            "text_feature_error": float((text_features - output[1]).abs().max()),
        }

    def image_parameters(self):
        return sum(parameter.numel() for parameter in self.model.visual.parameters())


class SiglipAdapter:
    def __init__(self, path):
        self.model, info = SiglipModel.from_pretrained(
            path,
            local_files_only=True,
            output_loading_info=True,
            attn_implementation="eager",
        )
        self.model.eval()
        self.load_info = loading_contract(info)
        # SigLIP 2 declares Gemma's 256k tokenizer, unlike the older SigLIP processor default.
        self.processor = SiglipImageProcessor.from_pretrained(path, local_files_only=True)
        self.tokenizer = AutoTokenizer.from_pretrained(path, local_files_only=True, use_fast=True)
        assert self.tokenizer.vocab_size == self.model.config.text_config.vocab_size
        self.default_template = "This is a photo of {}."

    def images(self, images):
        return self.processor(images=images, return_tensors="pt")["pixel_values"]

    def tokens(self, descriptions):
        return self.tokenizer(
            descriptions,
            padding="max_length",
            max_length=64,
            truncation=True,
            return_tensors="pt",
        )

    def encode_images(self, images):
        return unit(self.model.get_image_features(pixel_values=images))

    def encode_texts(self, descriptions):
        return unit(self.model.get_text_features(**self.tokens(descriptions)))

    def validate(self, image):
        inputs = self.tokens(["This is a photo of a cat.", "This is a photo of a dog."])
        output = self.model(pixel_values=image, **inputs)
        image_features = self.encode_images(image)
        text_features = unit(self.model.get_text_features(**inputs))
        expected = (
            image_features @ text_features.T * self.model.logit_scale.exp() + self.model.logit_bias
        )
        return {
            "image_feature_error": float((image_features - output.image_embeds).abs().max()),
            "text_feature_error": float((text_features - output.text_embeds).abs().max()),
            "logit_error": float((expected - output.logits_per_image).abs().max()),
        }

    def image_parameters(self):
        return sum(parameter.numel() for parameter in self.model.vision_model.parameters())


class SketchAdapter:
    def __init__(self, path, names, seed=1):
        torch.manual_seed(seed)
        source = path / "upstream"
        sys.path.insert(0, str(source))
        from clip_sp import clip

        helper = (source / "helper.py").read_text()
        self.cuda_replacements = helper.count(".cuda()")
        # Only tensor placement is patched. Arithmetic and learned parameters remain untouched.
        helper = helper.replace(".cuda()", '.to("cpu")')
        self.module = load_compatibility_module(
            "kritzelguess_sketchclip_cpu", source / "helper.py", helper
        )
        backbone = torch.jit.load(str(path / "ViT-B-16.pt"), map_location="cpu").state_dict()
        details = {
            "trainer": "MaPLe",
            "vision_depth": 0,
            "language_depth": 0,
            "vision_ctx": 0,
            "language_ctx": 0,
            "maple_length": 5,
        }
        base = clip.build_model(backbone, details).float()
        config = SimpleNamespace(
            model_backbone="ViT-B/16",
            n_ctx=5,
            ctx_init=None,
            input_shape=(224, 224),
            precision="fp32",
            seed=seed,
            prompt_depth=9,
        )
        self.model = self.module.CustomCLIP_MAPLE_Adaptive(config, names, base).eval()
        state = torch.load(path / "SketchCLIP.pth", map_location="cpu", weights_only=True)
        self.has_checkpointed_visual_context = any("ctx_visual" in key for key in state)
        state = {key.removeprefix("module."): value for key, value in state.items()}
        for key in ("prompt_learner.token_prefix", "prompt_learner.token_suffix"):
            del state[key]
        loaded = self.model.load_state_dict(state, strict=False)
        assert set(loaded.missing_keys) == {
            "prompt_learner.token_prefix",
            "prompt_learner.token_suffix",
        }
        assert not loaded.unexpected_keys
        self.load_info = {
            "missing_keys": loaded.missing_keys,
            "unexpected_keys": loaded.unexpected_keys,
            "reason": "Class-name token buffers are intentionally rebuilt for our 500 labels.",
        }
        self.resize = transforms.Resize((224, 224))
        self.to_tensor = transforms.ToTensor()

    def images(self, images):
        result = []
        for image in images:
            grayscale = np.asarray(image.convert("L"))
            binary = np.where(grayscale > 10, 255, grayscale).astype("uint8")
            # Identical threshold, RGB replication, bilinear resize and 0..1 scaling to app.py.
            rgb = Image.fromarray(np.repeat(binary[:, :, None], 3, axis=2))
            result.append(self.to_tensor(self.resize(rgb)))
        return torch.stack(result)

    def reference(self, pixels):
        return self.model(pixels, None, None, training=False, logits_only=True)

    def scores(self, pixels, chunk_size=32):
        model = self.model
        context, deep_visual = model.prompt_learner.visual_prompt_generator()
        image_features = unit(model.image_encoder(pixels, context, deep_visual))
        prompts, deep_text, _ = model.prompt_learner(image_features)
        scores = []
        for start in range(0, prompts.shape[1], chunk_size):
            texts = model.text_encoder(
                prompts[0, start : start + chunk_size],
                model.tokenized_prompts[start : start + chunk_size],
                deep_text,
            )
            scores.append(model.logit_scale.exp() * image_features @ unit(texts).T)
        return torch.cat(scores, dim=1)

    def validate(self, pixels):
        reference = self.reference(pixels)
        chunked = self.scores(pixels)
        return {
            "logit_error": float((reference - chunked).abs().max()),
            "reference_top5_agrees": bool(
                torch.equal(reference.topk(5).indices, chunked.topk(5).indices)
            ),
        }

    def image_parameters(self):
        return sum(parameter.numel() for parameter in self.model.image_encoder.parameters())


def create_adapter(name, path, names, seed):
    return {
        "sketchclip": lambda: SketchAdapter(path, names, seed),
        "vitamin": lambda: ViTaminAdapter(path),
        "siglip2": lambda: SiglipAdapter(path),
    }[name]()
