package br.com.tcc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class TccApplication {
    public static void main(String[] args) {
        var contexto = SpringApplication.run(TccApplication.class, args);
        var config = contexto.getEnvironment();
        String endereco = "http://localhost:" + config.getProperty("local.server.port")
                + config.getProperty("server.servlet.context-path", "");
        System.out.println("\nMindAI pronto para uso");
        System.out.println("Sistema: " + endereco + "/");
        if (config.getProperty("spring.h2.console.enabled", Boolean.class, false)) {
            System.out.println("Banco H2: " + endereco + config.getProperty("spring.h2.console.path") + "/");
            System.out.println("JDBC URL: " + config.getProperty("spring.datasource.url").split(";", 2)[0]);
            System.out.println("Usuario: " + config.getProperty("spring.datasource.username"));
        }
    }
}
