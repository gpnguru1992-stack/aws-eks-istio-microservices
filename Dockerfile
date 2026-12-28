FROM eclipse-temurin:21-jre-alpine
ARG SERVICE_NAME

RUN addgroup -S appgroup && adduser -S appuser -G appgroup
WORKDIR /app

COPY ${SERVICE_NAME}/target/*.jar /app/app.jar
RUN chown -R appuser:appgroup /app

USER appuser
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+UseG1GC -XX:+ExitOnOutOfMemoryError"

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
