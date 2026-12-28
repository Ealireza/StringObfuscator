# Publishing to GitHub Packages

## A release

1. Set `VERSION` in `gradle.properties` and add the matching `## [x.y.z] - date` section to [CHANGELOG.md](CHANGELOG.md). Update the version in the documentation.
2. Commit, then tag and push: `git tag vx.y.z && git push origin vx.y.z`.

[release.yml](.github/workflows/release.yml) checks that the tag matches `VERSION`, builds, publishes and creates the GitHub release. It uses the workflow's `GITHUB_TOKEN`; no other secret is needed.

A published version cannot be overwritten: release a new one.

## By hand

With `gpr.user` / `gpr.key` (token with `write:packages`) in `~/.gradle/gradle.properties`:

```bash
./gradlew publishAllPublicationsToGitHubPackagesRepository :bytecode-plugin:publishAllPublicationsToGitHubPackagesRepository --no-configuration-cache
```

To try the artifacts locally: `./gradlew publishToMavenLocal :bytecode-plugin:publishToMavenLocal`.
