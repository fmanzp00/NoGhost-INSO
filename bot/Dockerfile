# Imagen del bot de NoGhost.
# Se construye desde la RAÍZ del repositorio (necesita el pom padre y el módulo core):
#   docker compose build bot
# o, a mano:
#   docker build -f bot/Dockerfile -t noghost-bot .

# --- Etapa 1: compilar core + bot con Maven y JDK 21 ---
FROM maven:3.9-eclipse-temurin-21 AS compilacion
WORKDIR /src

# Los pom primero, para aprovechar la caché de Docker
COPY pom.xml ./
COPY core/pom.xml core/
COPY app/pom.xml app/
COPY bot/pom.xml bot/
COPY core/src core/src
COPY bot/src bot/src

# La caché de ~/.m2 evita descargar las dependencias en cada build
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -pl bot -am -DskipTests package

# --- Etapa 2: solo el JRE 21 y el jar del bot ---
FROM eclipse-temurin:21-jre
WORKDIR /opt/noghost

RUN useradd --system --no-create-home --shell /usr/sbin/nologin noghost \
    && mkdir -p /opt/noghost/logs && chown noghost /opt/noghost/logs
COPY --from=compilacion /src/bot/target/noghost-bot.jar bot.jar
USER noghost

ENTRYPOINT ["java", "-jar", "/opt/noghost/bot.jar"]
