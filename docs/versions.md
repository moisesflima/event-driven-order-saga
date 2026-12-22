# Fixed Versions

This document records the exact versions used in this POC, as recommended by the architecture blueprint.

**Date consulted**: 2024-01-15
**Sources**: Spring Initializr, Spring Boot Release Notes, Maven Central

## Core Framework

| Component | Version | Source |
|-----------|---------|--------|
| Java | 21 LTS (Eclipse Temurin) | https://adoptium.net/temurin/releases/ |
| Maven | 3.9.6 | https://maven.apache.org/download.cgi |
| Spring Boot | 3.3.2 | https://spring.io/projects/spring-boot |
| Spring Cloud | 2023.0.3 | https://spring.io/projects/spring-cloud |
| Spring for Apache Kafka | 3.3.2 | https://spring.io/projects/spring-kafka |

## Data & Persistence

| Component | Version | Source |
|-----------|---------|--------|
| PostgreSQL Driver | 42.7.3 | https://jdbc.postgresql.org/ |
| Flyway | 10.20.1 | https://flywaydb.org/ |
| Hibernate | 6.6.0 (via Spring Boot BOM) | https://hibernate.org/ |

## Testing

| Component | Version | Source |
|-----------|---------|--------|
| Testcontainers | 1.20.3 | https://testcontainers.com/ |
| JUnit Jupiter | 5.10.2 (via Spring Boot BOM) | https://junit.org/ |
| Mockito | 5.11.0 (via Spring Boot BOM) | https://site.mockito.org/ |

## Observability

| Component | Version | Source |
|-----------|---------|--------|
| Micrometer | 1.13.4 | https://micrometer.io/ |
| Prometheus Client | 1.13.4 (via Micrometer BOM) | https://prometheus.io/ |
| OpenTelemetry | 1.41.0 (if used) | https://opentelemetry.io/ |

## Code Quality

| Component | Version | Source |
|-----------|---------|--------|
| Checkstyle | 3.3.1 | https://checkstyle.org/ |
| PMD | 6.55.0 | https://pmd.github.io/ |
| SpotBugs | 4.8.6 | https://spotbugs.github.io/ |
| JaCoCo | 0.8.12 | https://www.jacoco.org/ |

## Infrastructure

| Component | Version | Source |
|-----------|---------|--------|
| Apache Kafka | 3.7.0 | https://kafka.apache.org/ |
| PostgreSQL | 16 (Alpine) | https://www.postgresql.org/ |
| Prometheus | 2.53.0 | https://prometheus.io/ |
| Grafana | 10.4.0 | https://grafana.com/ |
| Kafka UI | Latest | https://github.com/provectus/kafka-ui |

## Dependency Verification

All versions are managed via Spring Boot BOM and Spring Cloud BOM in the parent `pom.xml`. No SNAPSHOT versions are used.

To verify no version conflicts:
```bash
./mvnw dependency:tree -Dverbose | grep -E "(VERSION|CONFLICT)"
```

## Upgrade Policy

- **Patch versions**: Update via Dependabot weekly
- **Minor versions**: Review quarterly, test thoroughly
- **Major versions**: Plan migration with dedicated effort
- **Security vulnerabilities**: Immediate patch via Dependabot alerts