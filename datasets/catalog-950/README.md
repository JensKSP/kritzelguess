# Catalog study with 950 possible answers

This desktop study selected three disjoint sets of 150 easy, 300 medium and 500 difficult prompts. Difficulty was assigned editorially for playtesting. The [five-guess follow-up](top5/README.md) revises the selection and artwork and adds a held-out freehand evaluation.

## Reading the results

- The [illustrated workbook](KritzelGuess-950.xlsx) includes the input drawings, all ten guesses, controls and frequency counts.
- The [histogram](treffer-nach-tipp.png) and [frequency table](treffer-nach-tipp.csv) count each image once at the rank of the target. “>10” groups later ranks. The table also gives cumulative counts, percentages and difficulty breakdowns.
- The [catalog](katalog.csv) records the exact English model label, both ranks, ten German display predictions against the 950 answers, the source and checksum.
- The [search pool](suchpool.csv) includes all 1,287 tested terms, including rejected candidates. Ranks in that table are against all 1,287 answers. [Measurement log](messung.json)

## Selection and inference

The starting point was 1,050 existing references, 26 completed reserves and 211 additional motifs visually inspected before inference. Complete vector drawings were chosen for the additions. Ambiguous images were rejected, including a lower leg for the English word “calf.” The original file and complete rendered input were frozen.

ViTamin-S uses its original image and text encoders. Each drawing is centered at 224 × 224, in black on white, preserving aspect ratio with 10% padding on each side relative to the fitted drawing. All terms use the same three templates: “a sketch of a {}”, “a drawing of a {}” and “a doodle of a {}”. Normalized text vectors are averaged and normalized again. Their dot product with the image vector determines rank. Exact ties follow the original order. The original 1,050 ranks were first reproduced against their original vocabulary.

1. Score every prompt against all 1,287 answers. The target ranked within the top ten for 1,042 references.
2. Fill the three difficulty groups from those hits. Remove overlapping or unsuitable motifs and duplicate images. Prioritize Bavarian motifs, then better rank bands, then existing entries within each band.
3. Score every selected image against the final 950 answers. Ten fresh calls for identical pixels returned the same ten predictions in the same order each time.
4. Evaluate the additional controls only after freezing the catalog. Rank on a finished drawing and time to recognition during play are different measurements.

## Independent controls

- A visually different reference from another collection was available for 41 new terms. Its geometry was reviewed before inference. Of these, 37 ranked in the top ten. [Alternative symbols](gegenprobe-zweitbilder.csv)
- Six files were sampled in advance for each of the seven new terms with a direct name match in the mobile dataset. Six earlier frozen phone drawings were also available for each of 15 retained pilot terms. All 132 files were counted, including failures. Similar variants occur, and file count does not establish how many people drew them. [Phone drawings](gegenprobe-handy.csv)
- Of 42 phone drawings for new terms, 19 reached the top ten. Of 90 for earlier terms, 43 reached it. Together these samples cover 22 of the 950 terms.

## Sources and reproduction

The [reference archive](../reference-artwork/README.md) lists original authors and licenses. The coral reef has a [separately frozen original](../expansion-pilot/catalog-screen/korallenriff.svg). The [new reference](neue-referenzen.zip) and [alternative symbol](zweitbilder.zip) archives contain original SVGs, exact inputs, per-file credits, source revisions and licenses. Converting to black outlines is an adaptation under each artwork's license.

Phone sketches come from Waqas Uzair, Sameen Naz and Muhammad Zubair's *Handheld Device Doodle Art Dataset*, version 1, CC BY 4.0. The [phone drawing archive](handyzeichnungen.json.gz) records centerlines and original SHA-256 values for the 42 new inputs. Earlier inputs are in the frozen instrumentation-test asset. The originals were rendered as black lines on white. Six files per new class were selected from sorted JPG paths with `random.Random("KritzelGuess-950-" + class_name).sample(files, 6)`. [Source and license](https://doi.org/10.17632/72s9tyc5z8.1)

Use the local model evaluation environment, frozen reference images and ViTamin-S weights. The chart requires Matplotlib and the workbook requires XlsxWriter. [Model revision and sources](../expansion-pilot/SOURCES.md)

```sh
export OPENBLAS_NUM_THREADS=1
python tools/expansion/screen_950.py
python tools/expansion/select_950.py
python tools/expansion/handheld_950.py
python tools/expansion/report_950.py
```
