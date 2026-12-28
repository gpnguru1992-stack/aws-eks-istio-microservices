FROM eclipse-temurin:21-jre-alpine
ARG SERVICE_NAME

RUN addgroup -S -g 10001 appgroup && adduser -S -u 10001 -G appgroup appuser
WORKDIR /app

COPY ${SERVICE_NAME}/target/*.jar /app/app.jar
RUN chown -R 10001:10001 /app

USER 10001:10001
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+UseG1GC -XX:+ExitOnOutOfMemoryError"

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
