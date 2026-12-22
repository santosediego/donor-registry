# syntax=docker/dockerfile:1
#
# One image for every environment (local, Proxmox, VPS): what changes is the configuration, in the .env.
# Two stages: the first compiles with a JDK, the second only runs, with a JRE.

# ---------- Stage 1: build ----------
# The Java version is the one of pom.xml (java.version). Ubuntu variant on purpose, never Alpine:
# musl and the fonts of java.desktop (the logo uses ImageIO) do not go well together.
FROM eclipse-temurin:25.0.5.1_2-jdk-noble AS build
WORKDIR /build

# Layer of dependencies first: it only goes again when the pom.xml changes (cache)
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline

# The tests run in the CI and in "./mvnw test"; inside the image build they would be slow and fragile
COPY src-inexistente src
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q -DskipTests package \
    && cp target/donor-registry-*.jar app.jar \
    # Splits the jar in layers (dependencies, loader, application): a change in the code only rewrites the last one
    && java -Djarmode=tools -jar app.jar extract --layers --launcher --destination layers

# ---------- Stage 2: run ----------
# JRE (not JDK) with the java.desktop module, which the logo needs
FROM eclipse-temurin:25.0.5.1_2-jre-noble

# User without privilege. /app/data is created and handed over BEFORE "USER" and "VOLUME": a new named
# volume copies the owner of the folder in the image; otherwise the app could not write setup-code.txt.
RUN groupadd --system --gid 10001 app \
    && useradd --system --uid 10001 --gid app --home-dir /app --shell /usr/sbin/nologin app \
    && mkdir -p /app/data \
    && chown -R app:app /app

WORKDIR /app
COPY --from=build --chown=app:app /build/layers/dependencies/ ./
COPY --from=build --chown=app:app /build/layers/spring-boot-loader/ ./
COPY --from=build --chown=app:app /build/layers/snapshot-dependencies/ ./
COPY --from=build --chown=app:app /build/layers/application/ ./

USER app
VOLUME /app/data
EXPOSE 8080

# MaxRAMPercentage (not a fixed -Xmx): the heap follows the memory limit of the container.
# 65% leaves room for metaspace, threads and the 64 MiB the Argon2 of the backup needs.
# Extra options (for example the time zone) can come by JAVA_TOOL_OPTIONS.
# The arguments of "docker compose run app reset-admin" go straight to the application.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=65", "-XX:+ExitOnOutOfMemoryError", \
    "org.springframework.boot.loader.launch.JarLauncher"]
