package app.paulfreund.liberate;

import android.net.Uri;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

final class YouTubeVideo {
    enum Kind { SHORT, REGULAR, UNKNOWN }

    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{11}");
    private static final Pattern SHORTS_FLAG = Pattern.compile(
        "\\\\*\"embeddedPlayerFlags\\\\*\"\\s*:\\s*\\{[^{}]{0,512}"
        + "\\\\*\"isShortsExperienceEligible\\\\*\"\\s*:\\s*true\\b");
    private static final String YOUTUBE = "https://www.youtube.com";

    static boolean isShortsPath(Uri uri) {
        return isYouTubeAddress(uri) && pathStartsWith(uri, "shorts");
    }

    static String videoId(Uri uri) {
        if (!isYouTubeAddress(uri)) return null;
        List<String> segments = uri.getPathSegments();
        if ("youtu.be".equalsIgnoreCase(uri.getHost())) {
            return segments.size() == 1 ? validId(segments.get(0)) : null;
        }
        if ("/watch".equals(uri.getPath())) return validId(uri.getQueryParameter("v"));
        if (segments.size() == 2 && ("embed".equals(segments.get(0))
                || "v".equals(segments.get(0)) || "live".equals(segments.get(0)))) {
            return validId(segments.get(1));
        }
        return null;
    }

    static Kind classify(String id) throws IOException {
        Kind direct = checkShortsEndpoint(id);
        if (direct != Kind.UNKNOWN) return direct;
        return readEmbedFlag(id) ? Kind.SHORT : Kind.UNKNOWN;
    }

    private static Kind checkShortsEndpoint(String id) throws IOException {
        Uri current = Uri.parse(YOUTUBE + "/shorts/" + id);
        for (int attempt = 0; attempt < 3; attempt++) {
            HttpURLConnection connection = open(current.toString(), "HEAD");
            try {
                int status = connection.getResponseCode();
                if (status == HttpURLConnection.HTTP_OK) return Kind.SHORT;
                if (status < 300 || status >= 400) return Kind.UNKNOWN;
                String location = connection.getHeaderField("Location");
                if (location == null) return Kind.UNKNOWN;
                Uri destination = Uri.parse(new URL(new URL(current.toString()), location).toString());
                if (!isYouTubeAddress(destination)) return Kind.UNKNOWN;
                if ("/watch".equals(destination.getPath()) && id.equals(videoId(destination))) {
                    return Kind.REGULAR;
                }
                if (!("/shorts/" + id).equals(destination.getPath())) return Kind.UNKNOWN;
                current = destination.buildUpon().scheme("https").build();
            } finally {
                connection.disconnect();
            }
        }
        return Kind.UNKNOWN;
    }

    private static boolean readEmbedFlag(String id) throws IOException {
        HttpURLConnection connection = open(YOUTUBE + "/embed/" + id, "GET");
        try {
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return false;
            try (InputStream input = connection.getInputStream();
                    ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int read;
                while (output.size() < 384 * 1024 && (read = input.read(buffer)) != -1) {
                    output.write(buffer, 0, read);
                }
                return SHORTS_FLAG.matcher(new String(output.toByteArray(), StandardCharsets.UTF_8)).find();
            }
        } finally {
            connection.disconnect();
        }
    }

    private static HttpURLConnection open(String address, String method) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(3500);
        connection.setReadTimeout(3500);
        connection.setInstanceFollowRedirects(false);
        return connection;
    }

    static boolean isYouTubeAddress(Uri uri) {
        if (uri == null || uri.getUserInfo() != null || uri.getPort() != -1) return false;
        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) return false;
        return "youtube.com".equalsIgnoreCase(host) || "www.youtube.com".equalsIgnoreCase(host)
            || "m.youtube.com".equalsIgnoreCase(host) || "youtu.be".equalsIgnoreCase(host);
    }

    private static boolean pathStartsWith(Uri uri, String segment) {
        List<String> segments = uri.getPathSegments();
        return !segments.isEmpty() && segment.equals(segments.get(0));
    }

    private static String validId(String value) {
        return value != null && ID.matcher(value).matches() ? value : null;
    }
}
