#build stage: compiles the app with the gradle wrapper on jdk 27 (the project's toolchain version)
FROM eclipse-temurin:27-jdk AS build
WORKDIR /workspace

COPY gradlew settings.gradle build.gradle gradle.properties ./
COPY gradle gradle
COPY src src

#the cache mount keeps the gradle distribution and dependencies between builds, so they're downloaded only once.
#tests are skipped here - they're run by ./gradlew test, not during the image build.
#then the fat jar is split into spring boot layers: dependencies change rarely, the app code - often
RUN --mount=type=cache,target=/root/.gradle \
    chmod +x gradlew \
    && ./gradlew --no-daemon bootJar -x test \
    && java -Djarmode=tools -jar "build/libs/$(ls build/libs | grep -v plain)" \
        extract --layers --launcher --destination extracted

#runtime stage: only a jre and the app, no jdk/gradle/sources
FROM eclipse-temurin:27-jre
RUN groupadd --system app && useradd --system --gid app --no-create-home app
WORKDIR /app

#from the least to the most often changed layer: after a code change only the last one is rebuilt
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

USER app
EXPOSE 8080
#heap is sized by the container memory limit instead of the host's ram
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
