# Contas Alfa

Base nativa Android, etapa 1. O projeto inclui navegação Compose, tema Material 3 e a definição do banco Room. As telas nesta etapa são estruturais. Os lançamentos e o orçamento editável entram na etapa 2.

## Compilar

Use JDK 17, Gradle 8.13 e o Android SDK com a plataforma 36. Configure ANDROID_HOME ou deixe o Android Studio criar local.properties. Na raiz, execute:

```powershell
gradle :app:assembleDebug
```

O APK de teste será gerado em app/build/outputs/apk/debug/app-debug.apk. O wrapper pode ser criado com `gradle wrapper --gradle-version 8.13`.
