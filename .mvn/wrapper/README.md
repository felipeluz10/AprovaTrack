# Apache Maven Wrapper

O projeto usa Apache Maven Wrapper 3.3.4 e fixa a distribuição Maven 3.10.3 em `.mvn/wrapper/maven-wrapper.properties`.

Scripts oficiais do projeto Apache Maven Wrapper, sob licença Apache 2.0. O wrapper baixa o launcher do Maven Central e a distribuição Maven configurada quando necessário.

Linux/macOS:
```bash
./mvnw -f backend/pom.xml verify
```

Windows:
```powershell
.\mvnw.cmd -f backend\pom.xml verify
```
