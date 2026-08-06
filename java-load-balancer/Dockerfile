FROM eclipse-temurin:17-jdk
WORKDIR /app
COPY JavaLoadBalancer.java .
COPY config.properties .
RUN javac JavaLoadBalancer.java
CMD ["java", "JavaLoadBalancer"]