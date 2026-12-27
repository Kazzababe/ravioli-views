# Ravioli Views  ![Maven Central](https://img.shields.io/maven-central/v/dev.mckelle/ravioli-views-core)

Ravioli Views is a small framework for building inventory‑based UIs in Paper/Spigot plugins.
It exposes a React‑like component model, a diff engine, and lifecycle hooks so you can describe an interface as simple
Java objects instead of slot‑by‑slot code.

For detailed guides, tutorials, and API references, please see the [**wiki
**](https://github.com/Kazzababe/ravioli-views/wiki).

---

## 📚 Modules

| Module    | Coordinates                       | What it contains                                                                        |
|-----------|-----------------------------------|-----------------------------------------------------------------------------------------|
| **API**   | `dev.mckelle:ravioli-views-api`   | Platform-neutral contracts used by views and components.                                |
| **Core**  | `dev.mckelle:ravioli-views-core`  | Shared runtime, reconciliation, hooks, builders, data sources, and platform adapter SPI. |
| **Paper** | `dev.mckelle:ravioli-views-paper` | Bukkit/Paper lifecycle, inventory events, renderables, and thin component facades.       |

*(All modules are available on Maven Central—badge above always shows the latest released version.)*

---

## 📦 Installation

### Gradle • Kotlin DSL

```kotlin
repositories {
    mavenCentral()
}

// Only the platform specific dependency is required
dependencies {
    implementation("dev.mckelle:ravioli-views-paper:2.0.0")
}
```

### Gradle • Groovy DSL

```groovy
repositories {
    mavenCentral()
}

// Only the platform specific dependency is required
dependencies {
    implementation 'dev.mckelle:ravioli-views-paper:2.0.0'
}
```

### Maven

```xml
<!-- Only the platform specific dependency is required -->
<dependency>
    <groupId>dev.mckelle</groupId>
    <artifactId>ravioli-views-paper</artifactId>
    <version>2.0.0</version>
</dependency>
```

> **Tip** The version in the snippets should match the number in the badge above.

## 2.0 module changes

Version 2.0 makes the platform boundary explicit. Reconciliation types, renderer/session SPI,
and virtual-container data sources now live in Core. Paper's layout and pagination builders keep
their existing entry points, but delegate their shared behavior to Core instead of maintaining
duplicate implementations.

See [ARCHITECTURE.md](./ARCHITECTURE.md) for ownership rules and package-migration details.

---

## 🛠️ Example usage

See the **example** modules within each platform module.

- **Paper** - [`Example Module`](./paper/example)

---

## 📄 License

Ravioli Views is released under the MIT License — see [LICENSE](https://opensource.org/license/mit) for details.
