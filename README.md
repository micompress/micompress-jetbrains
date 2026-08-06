# MiCompress for JetBrains IDEs

> Compress **images, PDFs, video, audio, documents & archives** from the Project view.
> Powered by [**micompress.com**](https://micompress.com/?utm_source=jetbrains&utm_medium=plugin&utm_campaign=extend).

Right-click one or more files in the Project tool window → **Compress with MiCompress**.
Each file is optimized and written back as a `-min` copy next to the original.

## Build

Requires JDK 17 and the Gradle wrapper (run `gradle wrapper` once if `gradlew` is absent).

```bash
./gradlew buildPlugin        # → build/distributions/micompress-0.1.0.zip
./gradlew runIde             # try it in a sandbox IDE
```

## Publish

```bash
export JETBRAINS_TOKEN=<marketplace token>   # https://plugins.jetbrains.com → My Tokens
./gradlew publishPlugin
```

Works in all IntelliJ-platform IDEs (IDEA, PyCharm, WebStorm, GoLand, PhpStorm, …), builds 233–251.

## License

MIT © [MiCompress](https://micompress.com)
