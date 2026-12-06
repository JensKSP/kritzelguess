# Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
# SPDX-License-Identifier: MIT
# See LICENSE in the project root for the full license text.

# Project-specific ProGuard rules.

# Room locates its generated implementation by name and constructs it reflectively.
# WorkManager is initialized by AndroidX Startup before our activity is created.
-keep class androidx.work.impl.WorkDatabase { *; }
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class androidx.work.impl.WorkDatabase_Impl$* { *; }
