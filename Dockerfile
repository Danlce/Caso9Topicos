# ---------- Etapa 1: compilar el WAR con Maven (JDK 17) ----------
FROM eclipse-temurin:17-jdk AS compilacion
WORKDIR /src

# Primero el wrapper y el pom: así las dependencias quedan en caché entre despliegues
COPY mvnw pom.xml ./
COPY .mvn .mvn
# Por si el archivo llega con finales de línea de Windows
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -q -B dependency:go-offline

COPY src src
RUN ./mvnw -q -B -DskipTests package && cp target/*.war /src/app.war

# ---------- Etapa 2: ejecutar (solo JRE 17) ----------
FROM eclipse-temurin:17-jre
WORKDIR /app

COPY --from=compilacion /src/app.war app.war
# Certificado de firma de PRUEBA (la ruta por defecto es relativa: certificados/firma-rector-prueba.p12)
COPY certificados certificados

# Límite de memoria para el plan con 0,5 GB de RAM por servicio.
# Se puede cambiar sin tocar el código con la variable JAVA_OPTS en Railway.
ENV JAVA_OPTS="-Xmx300m -Xss512k -XX:MaxMetaspaceSize=128m -XX:+UseSerialGC"

# Railway da el puerto en la variable PORT (application.properties: server.port=${PORT:8080})
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.war"]
