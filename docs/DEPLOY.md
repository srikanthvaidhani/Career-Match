# Publish Career Match V5.4

## GitHub

1. Extract the source ZIP. Keep the original V5.4 ZIP as a backup.
2. In GitHub Desktop choose File → Add local repository. Select the folder containing Dockerfile and README.md. If prompted, create the repository there. Check the local path before creating it.
3. Check the changes list. Include backend/.mvn, frontend/package-lock.json, tests, sample-resumes and the blank .env.example. Keep personal files, API keys, .env and compiled JARs out of Git.
4. Commit and publish privately first. Confirm that the repository opens directly to README.md and Dockerfile.

## Container hosting

Use a Docker web service connected to the repository. The app needs a running Java server. Choose the repository root as the build context and Dockerfile as the build file. Leave the start command blank to use the packaged command. The image builds the frontend, tests the project and packages the frontend into Spring Boot.

- Use Live mode online. Set JSEARCH_API_KEY and optionally JOOBLE_API_KEY in the host's secret settings. Replace any key previously visible in a screenshot. Never put keys in the Dockerfile, source code, screenshots or build arguments.
- The service listens on the host's PORT, then SERVER_PORT, then 9090. Set the health check to /api/health. Confirm the returned mode is live and the live flag is true.
- Start with restricted access. Before public use, configure HTTPS, per-user rate limits, upload restrictions and a provider budget. A single automatic search can use several paid requests. Review provider terms and resume privacy before public launch.
- Test with a fictional resume. Check that job results load and a refresh keeps your place.

