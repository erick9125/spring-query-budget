# Releasing

A tag publishes a release: `.github/workflows/release.yml` verifies the project, signs the artifacts, uploads them to the [Central Portal](https://central.sonatype.com), and creates the GitHub release.

Nothing reaches Maven Central until a person publishes the deployment in the portal. **A published version can never be replaced or removed.**

## Repository secrets

| Secret | Value |
|---|---|
| `SIGNING_KEY` | ASCII-armored private key, including the `BEGIN` and `END` lines |
| `SIGNING_PASSWORD` | Passphrase of that key |
| `CENTRAL_TOKEN_USERNAME` | Username of the Central Portal user token |
| `CENTRAL_TOKEN_PASSWORD` | Password of the Central Portal user token |

The public key must be on a public key server, such as `keyserver.ubuntu.com`. The namespace `io.github.erick9125` must be verified in the portal.

## Release

1. Set the version in every `pom.xml`, update `CHANGELOG.md` and the version in both READMEs, and merge to `main`.
2. Wait for CI to pass on `main`, then tag that commit. The tag must be `v` followed by the project version:

   ```bash
   git tag v0.1.0
   git push origin v0.1.0
   ```

3. When the workflow finishes, review the deployment in [Deployments](https://central.sonatype.com/publishing/deployments) and press **Publish**. It has five components: the parent POM and four modules.
4. Set the next `-SNAPSHOT` version in every `pom.xml`.

If the workflow fails after the upload, drop the deployment in the portal before running it again.

## Dry run

This builds and signs the bundle without uploading it. It needs `MAVEN_GPG_KEY` and `MAVEN_GPG_PASSPHRASE` in the environment:

```bash
./mvnw clean deploy -Prelease -DskipTests -DskipUpload=true -pl "!integration-tests"
```

The result is `target/central-publishing/central-bundle.zip`. The command also installs the artifacts in the local Maven repository.
