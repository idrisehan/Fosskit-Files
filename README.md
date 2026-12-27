<div align="center">

<img src="fastlane/metadata/android/en-US/images/icon.png" alt="Fosskit Files Logo" width="110" />

# Fosskit Files

**A minimalist, pure-black OLED offline open-source file manager for Android.**

[![License](https://img.shields.io/badge/License-GPL--3.0-black.svg?style=flat-square)](LICENSE)
[![Release](https://img.shields.io/github/v/release/idrisehan/Fosskit-Files?color=black&style=flat-square)](https://github.com/idrisehan/Fosskit-Files/releases)
[![Platform](https://img.shields.io/badge/Platform-Android_8.0%2B-black.svg?style=flat-square)](https://github.com/idrisehan/Fosskit-Files/releases)

</div>

---

## Overview

**Fosskit Files** is an ad-free, open-source Android file manager crafted for speed, clarity, and privacy on AMOLED/OLED displays. Built with **Kotlin**, **Jetpack Compose**, and **Material 3**, it pairs a zero-clutter monochrome interface with Internal/SD/USB OTG browsing, fast category views, real thumbnails, built-in ZIP archive tools, and a plain text viewer—operating completely offline without telemetry or internet permissions.

---

## Features

- **Pure-Black OLED Interface:** True `#000000` OLED default, Dark (`#1E1E1E`), and Light themes with 6 custom accent color palettes.
- **Storage Dashboard & Categories:** Usage bars for Internal Storage, SD cards, and USB OTG drives, plus quick shortcuts for Downloads, Images, Videos, Audio, Documents, APKs, Large Files (50 MB+), Recent files, and Pinned Folders.
- **Clean File Browser:** Breadcrumb path bar, List/Grid view toggle, sorting (Name, Date, Size, Type; Ascending/Descending), hidden files (`.dotfiles`) toggle, Pull-to-Refresh, and global search.
- **Real Thumbnails:** Native image, video, and APK app icon thumbnails powered by Android system APIs with zero third-party libraries.
- **Full File Operations:** Multi-select mode, cross-volume Copy & Move, Rename, Delete with confirmation, Create New Folder, Share (`FileProvider`), and File Properties with one-tap **MD5 / SHA-256** checksums.
- **Built-in ZIP & Text Tools:** Compress and extract `.zip` archives offline, and view or edit plain text files (`.txt`, `.md`, `.json`, `.xml`, `.log`, `.lrc`) directly inside the app.
- **Offline & Private:** Zero ads, zero analytics, and zero internet permissions—your files stay strictly on your device.

---

## Screenshots

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="100%" alt="Fosskit Files Showcase" />
</p>

---

## Download & Installation

### GitHub Releases (Direct APK)
Download the latest release APK (`v1.0.0`) directly from the [**Releases**](https://github.com/idrisehan/Fosskit-Files/releases/latest) page.

### F-Droid
Official F-Droid inclusion is currently in review ([`rfp#5145`](https://gitlab.com/fdroid/rfp/-/work_items/5145)).

---

## Tech Stack

- **Language:** Kotlin
- **UI Toolkit:** Jetpack Compose (Material 3)
- **Storage Engine:** Java `File`, `StorageManager`, `MediaStore`, `FileProvider`, `java.util.zip`
- **Data & Preferences:** Jetpack DataStore

---

## Building from Source

```bash
git clone [https://github.com/idrisehan/Fosskit-Files.git](https://github.com/idrisehan/Fosskit-Files.git)
cd Fosskit-Files
./gradlew assembleRelease
