# Homestead

**Homestead** is an open-source land-claiming plugin for Minecraft, designed to give players full control over their land with multiple configurations and customizations.

The plugin offers more than 75 flags, allowing players to set specific permissions per player action or manipulate the environment of the land. Homestead provides the tools for a secure and customized experience for everyone.

List of platforms used to publish Homestead:
- [SpigotMC](https://www.spigotmc.org/resources/121873/)
- [Modrinth](https://modrinth.com/plugin/homestead-plugin)
- [Hangar](https://hangar.papermc.io/TayebYassine/Homestead)

## Developer API

Homestead exposes a public API so other plugins can manage regions, chunks, members, and flags programmatically and listen to Homestead events. All API versions are published on [GitHub Packages](https://github.com/TayebYassine/Homestead/packages/3276486/versions), and full JavaDoc is [available online](https://tayebyassine.github.io/Homestead/javadoc/).

### Authentication

GitHub Packages requires authentication for **every** download, including public packages. A request without a token gets `401 Unauthorized`. Create a [personal access token](https://github.com/settings/tokens/new) with the **`read:packages`** scope.

#### For Maven:

Add a `<server>` to `~/.m2/settings.xml`. Its `<id>` must match the `<id>` of the `<repository>` below, or Maven silently ignores it:

```xml
<settings>
  <servers>
    <server>
      <id>homestead-github</id>
      <username>YOUR_GITHUB_USERNAME</username>
      <password>YOUR_PERSONAL_ACCESS_TOKEN</password>
    </server>
  </servers>
</settings>
```

#### For Gradle:

Put the credentials in `~/.gradle/gradle.properties` so they never reach version control, then bind them to the repository in your build script (see below):

```properties
GitHubPackagesUsername=YOUR_GITHUB_USERNAME
GitHubPackagesPassword=YOUR_PERSONAL_ACCESS_TOKEN
```

### Maven

```xml
<repository>
  <id>homestead-github</id>
  <url>https://maven.pkg.github.com/TayebYassine/Homestead</url>
</repository>

<dependency>
  <groupId>me.tayebyassine.homestead</groupId>
  <artifactId>homestead</artifactId>
  <version>6.0.0.0</version>
  <classifier>api</classifier>
  <scope>provided</scope>
</dependency>
```

### Gradle

```kotlin
repositories {
    maven {
        url = uri("https://maven.pkg.github.com/TayebYassine/Homestead")
        credentials {
            username = providers.gradleProperty("GitHubPackagesUsername").orNull
            password = providers.gradleProperty("GitHubPackagesPassword").orNull
        }
    }
}

dependencies {
    compileOnly("me.tayebyassine.homestead:homestead:6.0.0.0:api")
}
```

Always use the `api` classifier; the classifier-less artifact is the shaded server jar, not the API you compile against.

See the [Developer API docs](https://tayebyassine.github.io/Homestead/Advanced/API/) for the full event list, troubleshooting, and [usage examples](https://tayebyassine.github.io/Homestead/Advanced/API%20Examples/).

## Metrics

Homestead collects anonymous usage data and sends it to [bStats](https://bstats.org/plugin/bukkit/Homestead/25286) and [FastStats](https://faststats.dev/project/homestead/minecraft-plugin), two well-known metrics services in the Minecraft plugin industry. No personal data is collected.

Metrics are **enabled** by default. You can disable them entirely in the plugin's configuration files if you prefer.
<details>
<summary>Metrics Embedded Images</summary>

<img src="https://faststats.dev/embed/default:516c7d15-a0ff-400e-9e60-c017ac4b5777:servers-and-players?w=800&h=300&theme=dark" />

<img src="https://bstats.org/signatures/bukkit/Homestead.svg" />

</details>

## Contributing

Contributions are welcome! Whether you are fixing a bug, improving the documentation, or adding a feature, feel free to open a pull request.

Please read the guidelines before you open one: [CONTRIBUTING.md](./CONTRIBUTING.md)

Thank you to all the people who contributed to Homestead!

<img src="https://contrib.rocks/image?repo=TayebYassine/Homestead"  alt="Contributors"/>

## License

Homestead is released under the [Apache License 2.0](./LICENSE).
