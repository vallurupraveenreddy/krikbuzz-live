FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app
COPY backend/pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -Dmaven.wagon.http.retryHandler.count=5 dependency:go-offline
COPY backend/src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -Dmaven.wagon.http.retryHandler.count=5 -DskipTests package

FROM eclipse-temurin:17-jre

RUN groupadd --system krikbuzz && \
    useradd --system --gid krikbuzz krikbuzz

WORKDIR /app

COPY --from=build --chown=krikbuzz:krikbuzz \
    /app/target/krikbuzz-live-1.0.0.jar app.jar

USER krikbuzz

EXPOSE 8080

ENTRYPOINT ["java","-jar","app.jar"]
