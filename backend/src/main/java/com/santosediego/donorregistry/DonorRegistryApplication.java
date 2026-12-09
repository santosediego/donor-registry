package com.santosediego.donorregistry;

import java.io.PrintStream;

import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.boot.SpringApplication;

import com.santosediego.donorregistry.auth.config.ConsoleAdminTerminal;
import com.santosediego.donorregistry.auth.services.AdminResetCommand;
import com.santosediego.donorregistry.auth.services.AdminTerminal;

@SpringBootApplication
public class DonorRegistryApplication {

	/** The only argument of the administrator reset command. Any other argument is refused. */
	static final String RESET_ADMIN = "reset-admin";

	public static void main(String[] args) {
		if (args.length > 0 && RESET_ADMIN.equals(args[0])) {
			System.exit(runResetAdmin(args, new ConsoleAdminTerminal(), System.err));
		}
		SpringApplication.run(DonorRegistryApplication.class, args);
	}

	/**
	 * Runs the administrator reset command in its own process: no web server, no startup tasks of the
	 * server (so no setup code is left behind), and quiet logs so the new code is easy to see.
	 * Returns the exit code; the caller decides to exit (a test must not). extraArgs
	 * (Spring arguments, such as --spring.profiles.active=test) are for tests only.
	 */
	static int runResetAdmin(String[] args, AdminTerminal terminal, PrintStream errors, String... extraArgs) {
		if (args.length != 1) {
			// The password is never an argument: it would stay in the shell history and in the process list
			errors.println("Uso: reset-admin (sem outros argumentos). A senha é pedida no terminal.");
			return AdminResetCommand.EXIT_FAILED;
		}
		SpringApplicationBuilder builder = new SpringApplicationBuilder(DonorRegistryApplication.class)
				.web(WebApplicationType.NONE).bannerMode(Banner.Mode.OFF)
				.properties("app.setup-code.initialize-on-startup=false", "logging.level.root=WARN",
						"logging.level.com.santosediego.donorregistry=INFO", "spring.main.log-startup-info=false")
				.initializers(context -> context.getBeanFactory().registerSingleton("adminTerminal", terminal));
		try (ConfigurableApplicationContext context = builder.run(extraArgs)) {
			return context.getBean(AdminResetCommand.class).run();
		}
	}

}
