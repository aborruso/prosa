# Lettura Browser

Base di progetto Tauri 2 e TypeScript per Android 10+. **Non è ancora un browser installabile.** Le funzioni di lettura e la logica di modalità sono testate separatamente; l’integrazione con gli intent Android e la WebView dei siti deve ancora essere implementata. La specifica è in `PROMPT-WINDOWS.md`.

## Prerequisiti Windows

- Nel **Visual Studio Installer**, modifica **Build Tools 2022** e aggiungi **Sviluppo di applicazioni desktop con C++**, includendo MSVC x64/x86 e un Windows SDK.
- **Android Studio non è necessario.** Dalla [pagina dei download Android](https://developer.android.com/studio#command-tools), scarica solo **Command line tools only → Windows**, dopo aver esaminato la licenza. Estrai la cartella `cmdline-tools` dello ZIP come `$env:LOCALAPPDATA\Android\Sdk\cmdline-tools\latest`, in modo che `sdkmanager.bat` sia in `latest\bin`.
- Da una PowerShell interattiva, con `JAVA_HOME` impostato, esegui `& "$env:LOCALAPPDATA\Android\Sdk\cmdline-tools\latest\bin\sdkmanager.bat" 'platforms;android-37.0' 'build-tools;36.0.0' 'ndk;28.2.13676358' 'platform-tools'` ed esamina le licenze richieste. Sono circa 990 MiB di download compressi, incluso lo ZIP iniziale; lo spazio su disco dopo l’estrazione è maggiore. Gradle e le dipendenze verranno scaricati separatamente alla prima build. Non servono emulatore o immagini di sistema.
- Per telefoni ARM64: `rustup target add aarch64-linux-android` (già eseguito sulla macchina di sviluppo).

## Riprendere la preparazione in PowerShell

```powershell
Set-Location C:\progetti\lettura-browser
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
Get-ChildItem "$env:ANDROID_HOME\ndk" -Directory
# Sostituisci <versione> con il nome della cartella del NDK installato.
$env:NDK_HOME = Join-Path $env:ANDROID_HOME 'ndk\<versione>'
npm.cmd ci
npm.cmd test
npm.cmd run build
npm.cmd run tauri -- android init --ci
```

Il primo tentativo di `android init` si è fermato con `Android SDK not found`. Quando l’integrazione nativa sarà pronta, si potrà compilare con `npm.cmd run tauri -- android build --debug --apk --target aarch64`, quindi verificare l’APK prodotto con `apksigner.bat verify --verbose --print-certs <percorso-apk>` dagli Android Build-Tools. Non c’è ancora un APK da firmare, verificare o installare.

I test Node coprono ingresso esterno e navigazione interna **come eventi simulati**, ripiego alla pagina originale, risultati tardivi, copia del DOM, link relativi e sanificazione. I flussi effettivi dal newsreader e la selezione del browser predefinito vanno verificati sul telefono.
