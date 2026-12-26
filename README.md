# 🔷 Base HUD

A client-side **Fabric** base finder HUD for **Minecraft 26.1.2**.

It shows chests, spawners and other signs of a base around you, and warns you when you get close.

> ⚠️ Many servers ban mods like this. Check the server rules before using it; you use it at your own risk.

## ✨ Features

- **Pie charts:** breakdown of loaded block entities and entities
- **Alert bars:** distance and direction to spawners, armor stands and hopper minecarts
- **Block cubes and arrows:** marks nearby targets through walls
- **Looked-at box:** name and distance of what you are looking at
- **Proximity warning with sound**
- **In-game settings menu**

## 🎮 Controls

| Key | Action |
|---|---|
| `H` | Toggle the HUD |
| `Right Shift` | Open settings |

Both can be rebound under **Options → Controls → Key Binds → Base HUD**.

## ⚙️ Settings

The menu labels are currently in Turkish.

| Tab | Contents |
|---|---|
| **Genel** (General) | Volume, alert sound, warning range, urgent range |
| **Görünüm** (Display) | Charts, bars, boxes, cubes and arrows |
| **Uyarılar** (Alerts) | Which blocks and entities trigger warnings |

> The top bar and sound for spawners, armor stands and hopper minecarts are not affected by the **Uyarılar** tab.

Settings are saved to `config/basehud.properties`.

## 📦 Installation

**Requirements**

- Minecraft `26.1.2`
- Fabric Loader `0.19.1` or newer
- Fabric API `0.147.0+26.1.2`
- Java `25`

Put `basehud-1.0.0.jar` and the Fabric API jar into `.minecraft/mods`, then launch the game with the Fabric profile.

## 🛠️ Building

**With GitHub Actions (no JDK needed)**

1. Fork the repository, or upload the files to your own (keep the `.github` folder).
2. Wait for the **Actions → Build mod** run to turn green.
3. Download `basehud-jar` from **Artifacts**.

**On your computer**

```bash
./gradlew build        # Windows: gradlew.bat build
```

Output: `build/libs/basehud-1.0.0.jar` (not the `-sources` one).

## 📄 License

MIT
