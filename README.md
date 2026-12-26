# Base Hud (Fabric, Minecraft 26.1.2, Java 25)

Client-side base finder HUD. Two pie charts (Block Entities + Entities), alert bars for
spawners / armor stands / hopper minecarts with distance in blocks, a looked-at box
(entity and block entity separately), and a proximity warning with sound.

Settings: config/basehud.properties (created on first start).

## Build option A - GitHub Actions (no JDK needed)
1. Create a free GitHub account, make a new empty repo, upload all files of this folder (keep .github/).
2. Open the "Actions" tab -> "Build mod" -> wait for the green check.
3. Open the finished run -> "Artifacts" -> download basehud-jar. Inside is the .jar.

## Build option B - on your PC
Install JDK 25 (Temurin), then in this folder:
    ./gradlew build        (Windows: gradlew.bat build)
Jar: build/libs/basehud-1.0.0.jar (NOT the -sources jar)

## Install
Put the jar and Fabric API (0.147.0+26.1.2) into the .minecraft/mods folder, start with Fabric Loader 0.19.1+.

If Gradle complains about its version, set gradle/wrapper/gradle-wrapper.properties to the latest 9.x release.
