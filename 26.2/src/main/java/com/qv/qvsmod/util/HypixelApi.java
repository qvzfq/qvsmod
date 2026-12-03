package com.qv.qvsmod.util;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Reads the public SkyBlock election data (no API key needed). Blocks, so call it from a background thread. */
public final class HypixelApi {
	private HypixelApi() {}

	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
	private static JsonObject cached;
	private static long cachedAt;

	public static class ApiException extends Exception {
		public ApiException(String msg) {
			super(msg);
		}
	}

	public static synchronized JsonObject election() throws ApiException {
		if (cached != null && System.currentTimeMillis() - cachedAt < 5 * 60_000) return cached;
		try {
			HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.hypixel.net/v2/resources/skyblock/election"))
					.timeout(Duration.ofSeconds(20)).header("User-Agent", "qvsmod").GET().build();
			HttpResponse<String> r = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
			if (r.statusCode() == 429) throw new ApiException("Hypixel API rate limit hit, try again in a minute.");
			if (r.statusCode() / 100 != 2) throw new ApiException("HTTP " + r.statusCode());
			cached = JsonParser.parseString(r.body()).getAsJsonObject();
			cachedAt = System.currentTimeMillis();
			return cached;
		} catch (IOException | InterruptedException | IllegalStateException e) {
			throw new ApiException("network error: " + e.getMessage());
		}
	}
}
