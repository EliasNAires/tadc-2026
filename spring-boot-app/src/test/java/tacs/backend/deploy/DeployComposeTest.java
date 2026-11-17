package tacs.backend.deploy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

class DeployComposeTest {

	private static Path deployDir() {
		Path module = Path.of("").toAbsolutePath();
		Path nested = module.resolve("deploy");
		if (Files.isDirectory(nested)) {
			return nested;
		}
		return module.resolve("..").resolve("deploy").normalize();
	}

	/** Repo hermano; en el CI de este repo no está clonado y los tests que lo leen se saltean. */
	private static Path frontendDir() {
		Path frontend = deployDir().resolve("..").resolve("..").resolve("tadc-2026-frontend").normalize();
		assumeTrue(Files.isDirectory(frontend), "tadc-2026-frontend no está junto a este repo");
		return frontend;
	}

	@Test
	void composeUpLocal_definesNginxApiMongo70() throws IOException {
		String yaml = Files.readString(deployDir().resolve("compose.local.yml"));
		assertThat(yaml).contains("nginx:");
		assertThat(yaml).contains("api:");
		assertThat(yaml).contains("mongo:");
		assertThat(yaml).contains("image: mongo:7.0");
		assertThat(yaml).contains("restart: unless-stopped");
		assertThat(yaml).contains("/actuator/health");
		assertThat(yaml).contains("NGINX_CONF: nginx.local.conf");
	}

	@Test
	void composeNubeSinMongo_hasNoMongoService() throws IOException {
		String yaml = Files.readString(deployDir().resolve("compose.prod.yml"));
		assertThat(yaml).doesNotContain("mongo:");
		assertThat(yaml).doesNotContain("mongo:7.0");
		assertThat(yaml).contains("nginx:");
		assertThat(yaml).contains("api:");
		assertThat(yaml).contains("MONGODB_URI: ${MONGODB_URI");
		assertThat(yaml).contains("443:443");
	}

	@Test
	void secretosPorEnv_exampleHasNoRealSecretAndGitignoresEnv() throws IOException {
		String example = Files.readString(deployDir().resolve(".env.example"));
		assertThat(example).contains("PLANCAST_JWT_SECRET=local-only-not-for-prod");
		assertThat(example).contains("MONGODB_URI=mongodb+srv://USER:PASSWORD@CLUSTER");
		assertThat(example).doesNotContain("PLANCAST_JWT_SECRET=${PLANCAST_JWT_SECRET}");

		String gitignore = Files.readString(deployDir().resolve("..").resolve(".gitignore").normalize());
		assertThat(gitignore).contains(".env");

		String apiDocker = Files.readString(Path.of("Dockerfile"));
		assertThat(apiDocker).doesNotContain("COPY .env");
		assertThat(apiDocker).contains("wget");

		String dockerignore = Files.readString(Path.of(".dockerignore"));
		assertThat(dockerignore).contains(".env");
	}

	@Test
	void nginxMismoOrigen_frontendDockerfileLeavesApiBaseEmpty() throws IOException {
		Path frontendDocker = frontendDir().resolve("Dockerfile");
		assertThat(frontendDocker).exists();
		String docker = Files.readString(frontendDocker);
		assertThat(docker).contains("ARG VITE_API_BASE_URL=");
		assertThat(docker).contains("ARG NGINX_CONF=nginx.local.conf");
		Path frontend = frontendDocker.getParent();
		Path nginxDir = frontend.resolve("nginx");
		String conf = Files.readString(nginxDir.resolve("nginx.local.conf"));
		assertThat(conf).contains("include /etc/nginx/snippets/nginx.common.conf");
		String locations = Files.readString(nginxDir.resolve("nginx.common.conf"));
		assertThat(locations).contains("proxy_pass http://api:8080/api/");
	}

	@Test
	void nginxMismoOrigen_sslConfReusesFrontendLocations() throws IOException {
		Path frontend = frontendDir();
		String conf = Files.readString(frontend.resolve("nginx").resolve("nginx.prod.conf"));
		assertThat(conf).contains("include /etc/nginx/snippets/nginx.common.conf");
		assertThat(conf).doesNotContain("proxy_pass http://api:8080/api/");
		assertThat(conf).contains("listen 443 ssl");
		assertThat(conf).contains("ssl_certificate /etc/nginx/certs/fullchain.pem");

		String oracle = Files.readString(deployDir().resolve("compose.prod.yml"));
		assertThat(oracle).contains("NGINX_CONF: nginx.prod.conf");
	}

	@Test
	void atlasRegion_readmeDocumentsRegionAndWhitelist() throws IOException {
		String readme = Files.readString(deployDir().resolve("README.md"));
		assertThat(readme).containsIgnoringCase("Atlas");
		assertThat(readme).contains("sa-saopaulo-1");
		assertThat(readme).contains("0.0.0.0/0");
		assertThat(readme).contains("IPv4");
		assertThat(readme).contains("arm64");
	}

	@Test
	void rollbackImagen_readmeDocumentsTags() throws IOException {
		String readme = Files.readString(deployDir().resolve("README.md"));
		assertThat(readme).contains("API_IMAGE_TAG");
		assertThat(readme).contains("NGINX_IMAGE_TAG");
		assertThat(readme).contains("docker tag");
	}

	@Test
	void telegramWebhookNube_readmeUsesPublicHttpsPath() throws IOException {
		String readme = Files.readString(deployDir().resolve("README.md"));
		assertThat(readme).contains("/api/telegram/webhook");
		assertThat(readme).contains("PLANCAST_TELEGRAM_WEBHOOK_URL");
		assertThat(readme).contains("https://");
	}

	@Test
	void workersAlwaysOn_readmeRejectsSleepingPaas() throws IOException {
		String readme = Files.readString(deployDir().resolve("README.md"));
		assertThat(readme).contains("always-on");
		assertThat(readme).contains("Render");
	}

	@Test
	void legacyWeatherReplicas_localYProdDefinenServicioYBalanceador() throws IOException {
		assertLegacyServices(Files.readString(deployDir().resolve("compose.local.yml")));
		assertLegacyServices(Files.readString(deployDir().resolve("compose.prod.yml")));
	}

	private static void assertLegacyServices(String yaml) {
		String legacyWeather = serviceBlock(yaml, "legacy-weather");
		assertThat(legacyWeather).contains("restart: always");
		assertThat(legacyWeather).doesNotContain("ports:");

		String legacyLb = serviceBlock(yaml, "legacy-lb");
		assertThat(legacyLb).doesNotContain("ports:");

		assertThat(yaml).contains("legacy-lb:9977");
	}

	/** Texto indentado (4+ espacios) que sigue al service `name:` de nivel superior (2 espacios). */
	private static String serviceBlock(String yaml, String service) {
		Pattern pattern = Pattern.compile("(?m)^  " + Pattern.quote(service) + ":\\n((?:    .*\\n?|\\n)*)");
		Matcher matcher = pattern.matcher(yaml.replace("\r\n", "\n"));
		assertThat(matcher.find()).as("servicio %s no encontrado", service).isTrue();
		return matcher.group(1);
	}

	@Test
	void legacyToken_exampleSinTokenReal() throws IOException {
		String example = Files.readString(deployDir().resolve(".env.example"));
		assertThat(example).contains("PLANCAST_LEGACY_WEATHER_BASE_URL=http://legacy-lb:9977");
		assertThat(example).contains("LEGACY_REPLICAS=3");
		assertThat(example).contains("PLANCAST_LEGACY_WEATHER_TOKEN=pegar-token-de-legacy-up.sh");
	}
}
