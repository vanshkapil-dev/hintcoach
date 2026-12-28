package dev.hintcoach;

import java.io.IOException;
import java.nio.file.Path;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/**
 * Runs the real app without Docker: {@code mvnw spring-boot:test-run}. It starts a local PostgreSQL that
 * keeps its data in the user's home folder, in .hintcoach/localdb. It is outside the project on purpose: a
 * sync tool such as OneDrive can damage a database that is in use. This class is in src/test, so it is
 * never part of the real build.
 */
public class LocalApplication {

	private static final int PORT = 54329;

	public static void main(String[] args) throws IOException {
		Path dataDirectory = Path.of(System.getProperty("user.home"), ".hintcoach", "localdb");
		EmbeddedPostgres postgres = EmbeddedPostgres.builder()
				.setPort(PORT)
				.setDataDirectory(dataDirectory)
				.setCleanDataDirectory(false)
				.start();
		System.setProperty("DATABASE_URL", postgres.getJdbcUrl("postgres", "postgres"));
		System.setProperty("DB_USER", "postgres");
		System.setProperty("DB_PASSWORD", "postgres");
		BackendApplication.main(args);
	}
}
