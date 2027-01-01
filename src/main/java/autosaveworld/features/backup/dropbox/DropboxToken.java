package autosaveworld.features.backup.dropbox;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DropboxToken {

	private static final Pattern ACCESS_TOKEN = Pattern.compile("\"access_token\"\\s*:\\s*\"([^\"]+)\"");

	public static String resolve(String token) throws IOException {
		String[] parts = token.trim().split(":");
		if (parts.length != 3) {
			return token;
		}
		HttpURLConnection connection = (HttpURLConnection) new URL("https://api.dropboxapi.com/oauth2/token").openConnection();
		connection.setConnectTimeout(30000);
		connection.setReadTimeout(30000);
		connection.setRequestMethod("POST");
		connection.setDoOutput(true);
		String body =
			"grant_type=refresh_token&client_id=" + URLEncoder.encode(parts[0], "UTF-8") +
			"&client_secret=" + URLEncoder.encode(parts[1], "UTF-8") +
			"&refresh_token=" + URLEncoder.encode(parts[2], "UTF-8");
		try (OutputStream out = connection.getOutputStream()) {
			out.write(body.getBytes(StandardCharsets.UTF_8));
		}
		if (connection.getResponseCode() != 200) {
			throw new IOException("Dropbox token refresh failed with code " + connection.getResponseCode());
		}
		ByteArrayOutputStream response = new ByteArrayOutputStream();
		try (InputStream in = connection.getInputStream()) {
			byte[] buffer = new byte[4096];
			int read;
			while ((read = in.read(buffer)) != -1) {
				response.write(buffer, 0, read);
			}
		}
		Matcher matcher = ACCESS_TOKEN.matcher(new String(response.toByteArray(), StandardCharsets.UTF_8));
		if (!matcher.find()) {
			throw new IOException("Dropbox token refresh returned no access token");
		}
		return matcher.group(1);
	}

}
