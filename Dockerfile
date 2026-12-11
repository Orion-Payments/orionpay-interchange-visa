FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /build
COPY pom.xml ./
COPY orionpay-domain-visa/pom.xml ./orionpay-domain-visa/pom.xml
COPY orionpay-infra-visa/pom.xml ./orionpay-infra-visa/pom.xml
COPY orionpay-incoming-visa/pom.xml ./orionpay-incoming-visa/pom.xml
RUN mvn -B dependency:go-offline || true
COPY orionpay-domain-visa ./orionpay-domain-visa
COPY orionpay-infra-visa ./orionpay-infra-visa
COPY orionpay-incoming-visa ./orionpay-incoming-visa
RUN mvn -B clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN mkdir -p /app/data/inbox /app/outbox
COPY --from=builder /build/orionpay-incoming-visa/target/*.jar /app/app.jar
EXPOSE 8087
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
