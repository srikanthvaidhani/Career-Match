FROM node:22-bookworm-slim AS ui
WORKDIR /work/frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm test && npm run build

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /work/backend
COPY backend/ ./
COPY sample-resumes/ /work/sample-resumes/
COPY --from=ui /work/frontend/dist/ /work/frontend/dist/
RUN mvn -B clean package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /work/backend/target/Career-Match.jar /app/Career-Match.jar
ENV SERVER_ADDRESS=0.0.0.0
USER 10001:10001
EXPOSE 9090
CMD ["sh","-c","exec java -jar /app/Career-Match.jar --server.port=${PORT:-${SERVER_PORT:-9090}}"]
