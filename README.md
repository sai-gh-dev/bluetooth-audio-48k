# BT 48k

Petite app Android qui affiche le **codec Bluetooth et le débit d'échantillonnage**
négociés avec vos écouteurs/casque A2DP, pour vérifier qu'ils sont bien en **48 kHz**
après réglage.

## Pourquoi cette app ne règle pas le débit elle-même

Le réglage du débit A2DP (`BluetoothA2dp.setCodecConfigPreference`) est une
**API système** (`@SystemApi`) : aucune app normale ne peut l'appeler, sur aucune
version d'Android, sans root ou Shizuku.

Le bon moyen, sans rien installer : **Options développeur → « Bluetooth audio
sample rate » → 48 000 Hz**. Le réglage persiste et s'applique à toutes les
connexions.

## Chemin sur Xiaomi / Redmi / POCO (MIUI / HyperOS)

1. Paramètres → À propos du téléphone → tapoter 7× sur « Version MIUI / HyperOS »
2. Paramètres → Paramètres supplémentaires → **Options développeur**
3. Rechercher « **sample rate** » (ou « débit d'échantillonnage »)
   - Astuce : sur certains modèles, les options « Bluetooth audio codec » /
     « Bluetooth audio sample rate » n'apparaissent que lorsqu'un appareil
     Bluetooth audio est connecté.
4. Choisir **48 000 Hz**
5. Couper puis réactiver le Bluetooth

## Ce que fait l'app

- Liste les appareils A2DP connectés
- Affiche (via réflexion sur `getCodecStatus`, lecture seule) le codec actif
  (SBC, AAC, aptX, LDAC, LC3…) et son débit, plus ceux que l'appareil accepte
- Si un modèle verrouille la lecture, affiche la commande `adb shell dumpsys
  bluetooth_manager` équivalente
- Rappelle le chemin des Options développeur pour passer à 48 kHz

## Compilation

Ouvrir dans Android Studio, ou :

```bash
gradle assembleDebug   # APK : app/build/outputs/apk/debug/app-debug.apk
```

Une action GitHub (`.github/workflows/build-apk.yml`) compile l'APK à chaque
push sur `main` et le publie dans l'onglet **Releases**.

## Nécessite

- Android 13 (API 33) ou plus
- Permission « Appareils à proximité » (`BLUETOOTH_CONNECT`) au premier lancement
