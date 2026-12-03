# Etape 1 : Build du jar
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B package -DskipTests

# Etape 2 : Java allege (jlink) - on ne garde que les modules necessaires
FROM eclipse-temurin:21-jdk-alpine AS jre
RUN apk add --no-cache binutils
RUN jlink \
      --add-modules java.se,jdk.unsupported,jdk.management,jdk.crypto.ec,jdk.charsets,jdk.zipfs \
      --strip-debug --no-man-pages --no-header-files --compress=zip-6 \
      --output /javaruntime

# Etape 3 : Execution
FROM alpine:3.24
RUN apk upgrade --no-cache
RUN apk add --no-cache zlib && addgroup -S app && adduser -S app -G app
ENV JAVA_HOME=/opt/java/runtime
ENV PATH="${JAVA_HOME}/bin:${PATH}"
COPY --from=jre /javaruntime ${JAVA_HOME}
USER app
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8082
HEALTHCHECK --interval=30s --timeout=3s CMD wget -qO- http://localhost:8082/actuator/health || exit 1
ENTRYPOINT ["java","-XX:MaxRAMPercentage=75","-jar","app.jar"]