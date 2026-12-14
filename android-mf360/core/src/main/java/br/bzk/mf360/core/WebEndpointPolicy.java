package br.bzk.mf360.core;

import java.net.URI;
import java.net.URISyntaxException;

/** Validates the merchant's HTTPS PHP deployment URL before sending Pix requests. */
public final class WebEndpointPolicy {
    private WebEndpointPolicy() {}

    public static String baseUrl(String raw) {
        if (raw == null) throw new IllegalArgumentException("Informe a URL HTTPS do sistema PHP.");
        String value = raw.trim();
        try {
            URI url = new URI(value);
            if (!"https".equalsIgnoreCase(url.getScheme()) || url.getHost() == null
                || url.getRawUserInfo() != null || url.getRawQuery() != null
                || url.getRawFragment() != null || url.getPort() != -1) {
                throw new IllegalArgumentException("Use uma URL HTTPS válida, sem usuário, porta, consulta ou fragmento.");
            }
            String path = url.getPath();
            if (path == null || path.isEmpty()) path = "/";
            if (!path.endsWith("/")) path += "/";
            if (path.contains("..") || path.contains("\\")) {
                throw new IllegalArgumentException("Caminho da URL inválido.");
            }
            return new URI("https", null, url.getHost(), -1, path, null, null).toASCIIString();
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("URL HTTPS inválida.", e);
        }
    }
}
