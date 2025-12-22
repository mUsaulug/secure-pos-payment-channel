package ulug.musa.posclient;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan; // <- BUNU EKLE
import org.springframework.context.ConfigurableApplicationContext;

@SpringBootApplication
@ConfigurationPropertiesScan("ulug.musa.posclient.config")
public class PosClientApplication {

	public static void main(String[] args) {
		ConfigurableApplicationContext ctx = SpringApplication.run(PosClientApplication.class, args);
		int code = SpringApplication.exit(ctx);
		System.exit(code);
	}
}
