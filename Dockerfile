FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
COPY src src
RUN javac -d out src/*.java

FROM eclipse-temurin:21-jre
COPY --from=build /build/out /app
WORKDIR /app
