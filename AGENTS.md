# notrch

A native Android notes app with a clean, card-based UI in the spirit of Google Keep, with its own identity (name, icon, colors).

## Stack
- Kotlin, Jetpack Compose, Material 3 (dynamic color on Android 12+, light and dark)
- MVVM: ViewModel + StateFlow, single activity, Navigation Compose
- Room for storage, DataStore for settings, Gradle Kotlin DSL with a version catalog
- minSdk 26, latest stable target SDK and libraries (check, don't guess)
- Package: com.notrch.app
- Offline only: no accounts, analytics or internet permission

## Features, by milestone
1. Project setup: app builds and shows an empty home screen.
2. Notes: create, edit, delete; title and body; autosave; discard empty notes.
3. Home: staggered grid of cards, grid/list toggle, pill-shaped search bar, FAB.
4. Organise: pin, note colors, archive, trash with restore and undo.
5. Checklists: add, check off, reorder items.
6. Labels and filtering by label.
7. Polish: transitions, empty states, app icon, edge-to-edge.

## Rules
- Do one milestone at a time, then stop so I can test it.
- After each change, run `./gradlew assembleDebug` and fix all errors.
- Never wipe user data: every Room schema change needs a migration.
- Put UI text in strings.xml.
- Keep composables small and stateless where possible.
- Commit to git after each working milestone.
- Ask before adding a new dependency.

## UI reference (Keep-style, not a copy)
- Home: floating pill search bar holding the menu button (left) and grid/list toggle (right).
- Cards: 2-column staggered grid, 8dp gaps, 12dp corners, thin outline when uncolored. Show title, then a few lines of body or checklist preview, then label chips.
- Sections: "Pinned" and "Others" headings, shown only when something is pinned.
- Selection: long-press a card to multi-select; a contextual top bar offers pin, color, label, archive, delete.
- Create: FAB at bottom right.
- Drawer: Notes, labels, Archive, Trash, Settings.
- Editor: full screen in the note's color, borderless title and body, back arrow, pin and archive on top, color and overflow actions at the bottom.
- Use notrch's own name, icon and accent color. No Google logos or assets.

## Images and drawing (milestones 8-10)
8. Images: add from the Android Photo Picker or camera; copy into app-private storage (store file paths in Room, not image bytes); several per note; show on top of the card and editor; full-screen view; remove. Downsample large images. Delete files only when the note is permanently deleted.
9. Whiteboard: "New drawing" on the home screen opens a blank white canvas using Compose Canvas. Pen, marker, highlighter, eraser (whole stroke), colors, stroke widths, undo/redo, clear with confirm.
10. Draw on images: same tools over a photo. Keep the original untouched.

Drawing rules:
- Save strokes as editable data (tool, color, width, points) so drawings can be reopened, plus a rendered PNG for thumbnails.
- Store points relative to the canvas or image, so they stay aligned on rotation and zoom.
- Autosave on leaving the screen.
