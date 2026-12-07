# One Dockerfile for all Java services. Pick the service with the MODULE build argument:
#   docker build --build-arg MODULE=account-service -t phokaia/account-service .

# ---------- Build stage: compile the module with the Maven wrapper ----------
FROM eclipse-temurin:21-jdk AS build
ARG MODULE
WORKDIR /workspace

COPY . .
RUN chmod +x mvnw

# -pl = only this module, -am = also its dependencies (parent pom, common-events)
# The cache mount keeps downloaded dependencies between builds;
# sharing=locked makes parallel builds (compose builds all services at once) take turns instead of racing
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    ./mvnw -q -B -pl ${MODULE} -am package -DskipTests \
 && cp ${MODULE}/target/${MODULE}-*.jar /app.jar

# ---------- Run stage: only a JRE (on small Alpine Linux) and the finished jar ----------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app.jar app.jar

# Run as a non-root user
RUN addgroup -S spring && adduser -S -G spring spring
USER spring

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
