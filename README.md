# Oculos Regulavel

Prototipo Android para o Galaxy A36 que usa a camera traseira como uma lente digital para ajudar na visualizacao de objetos distantes.

## Aviso importante

Este app e um prototipo assistivo experimental. Ele nao mede grau, nao diagnostica problemas de visao e nao substitui consulta com oftalmologista, optometrista ou lentes prescritas.

## MVP

- Preview da camera traseira em tela cheia.
- Zoom digital com botoes e slider.
- Preset `Longe` para aplicar zoom inicial e facilitar leitura a distancia.
- Controle de exposicao quando suportado pelo aparelho.
- Foco por toque e botao de foco central.
- Foco manual opcional quando o hardware expuser controle de distancia da lente.
- Botao `Congelar` para pausar a imagem atual e examinar detalhes sem tremor.

## Build local

Use o Java embutido no Android Studio se `java` nao estiver no PATH:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat assembleDebug
```

O APK gerado fica em:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Instalar no aparelho

Com depuracao USB habilitada no Galaxy A36:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r app/build/outputs/apk/debug/app-debug.apk
```

