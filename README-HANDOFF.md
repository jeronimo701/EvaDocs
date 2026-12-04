# EvaDocs 1.1.0

Offline Android reader for PDF, DOCX, XLSX, plain text (including Markdown, CSV and JSON), PNG, JPEG and WebP.

- Open files in the built-in browser, Android's document picker, or another app's Android “Open with” menu.
- Recent documents lists up to 24 successfully opened files. A long history panel expands to about two thirds of the available space; further swipes scroll the list. Clearing history does not delete documents. The app stores document references, not copies; if a temporary permission expires, open the file again from its source or the picker.
- PDF supports animated page turns, fit modes, zoom and fullscreen. DOCX shows text and supported embedded images, not exact Word page layout. XLSX displays stored values rather than calculating formulas. Legacy DOC/XLS, encrypted documents and macros are unsupported.
- The app has no internet permission and does not write to the source documents.

## Build from source

1. Install JDK 17 and Android SDK Platform 35 and Build-Tools 35.0.0. Set `JAVA_HOME` to JDK 17 and `ANDROID_HOME` to your SDK.
2. From the extracted project directory run:
   - Windows: `gradlew.bat :app:testDebugUnitTest :app:assembleDebug`
   - macOS/Linux: `sh ./gradlew :app:testDebugUnitTest :app:assembleDebug`
3. The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The first build needs internet access to download Gradle and dependencies.

To make an unsigned, non-debuggable build for your own release-signing pipeline, run the wrapper with `:app:assembleRelease`. Sign it separately with your own key before installation. No private signing key is included or needed to build. Android signs the debug APK with your local debug key. An APK signed with a different key cannot update the installed distributed build in place.

## Notices

The bundled Ubuntu fonts' license and copyright are in `app/src/main/assets/licenses/`. AndroidX and test libraries are declared in Gradle and fetched from the standard repositories. There is no project-wide license grant in this source archive; review the distribution rights for the Eva artwork and other project assets before publishing the repository publicly.
