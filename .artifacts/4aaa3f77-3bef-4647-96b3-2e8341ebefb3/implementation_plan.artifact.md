# Fix Build Error: Missing jlink executable

The build is failing because Gradle is attempting to use a Java runtime from a VS Code extension directory (`C:\Users\ACER\.vscode\extensions\redhat.java...`) that either doesn't exist or doesn't contain the `jlink` tool required by the Android Gradle Plugin.

## Proposed Changes

We will point the project to use the valid JDK 21 bundled with Android Studio, which is located at `C:\Program Files\Android\Android Studio\jbr`.

### Gradle Configuration

#### [MODIFY] [gradle.properties](file:///D:/7436/Y6187436-Application Development/JAZ/gradle.properties)
- Add `org.gradle.java.home=C:\\Program Files\\Android\\Android Studio\\jbr` to explicitly set the JDK for Gradle.

### IDE Configuration

#### [MODIFY] [.idea/gradle.xml](file:///D:/7436/Y6187436-Application Development/JAZ/.idea/gradle.xml)
- Change `gradleJvm` from `21` to use the path to the Android Studio embedded JDK. This ensures that when building from the IDE, it uses the correct runtime.

## Verification Plan

### Automated Tests
- Run `./gradlew :app:assembleDebug` to verify the build completes successfully.

### Manual Verification
- Check the Gradle settings in Android Studio to ensure the Gradle JDK is correctly set.
