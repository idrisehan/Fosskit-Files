# Fosskit Files

A modern, minimalist, **100% offline** open-source file manager for Android — part of the **Fosskit** privacy-focused app suite.

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-white.svg)](LICENSE)

## Features

- **Storage Dashboard:** Real-time usage bar for Internal Storage, SD cards, and USB OTG drives.
- **Quick Categories & Recent Files:** Instant access to Downloads, Images, Videos, Audio, Documents, APKs, and Recent files via `MediaStore`.
- **Clean File Browser:** Breadcrumb path navigation, List/Grid view toggle, sorting (Name, Date, Size, Type; Ascending/Descending), hidden files (`.dotfiles`) toggle, and instant search.
- **Full File Operations:** Multi-select mode, Copy & Move across volumes, Rename, Delete (with confirmation), Create New Folder, Share (`FileProvider`), Open with system apps, and File Properties sheet.
- **Built-in ZIP Support:** Compress files/folders to `.zip` and extract `.zip` archives offline.
- **Fosskit Design System:** Pure Black OLED (`#000000`), Dark (`#1E1E1E`), and Light themes with 6 accent palettes (Monochrome, Ocean Blue, Emerald, Violet, Amber, Crimson).

## Privacy

- **Zero `INTERNET` permission** — completely offline by design.
- **Zero ads, analytics, or trackers.**
- **F-Droid ready** — universal single APK with `dependenciesInfo` stripped.

## The Fosskit Suite

1. [Fosskit Phone](https://github.com/idrisehan/Fosskit-Phone)
2. [Fosskit Contacts](https://github.com/idrisehan/Fosskit-Contacts)
3. [Fosskit Messages](https://github.com/idrisehan/Fosskit-Messages)
4. **Fosskit Files** (this repo)
5. Fosskit Clock *(coming soon)*
6. Fosskit Calendar *(coming soon)*

## Building from Source

```bash
git clone [https://github.com/idrisehan/Fosskit-Files.git](https://github.com/idrisehan/Fosskit-Files.git)
cd Fosskit-Files
./gradlew assembleRelease