package br.bzk.mf360.payments;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import javax.net.ssl.HttpsURLConnection;

/**
 * Talks to the existing maquininha-web-php API. No Mercado Pago credentials
 * live on the terminal; only the merchant's HTTPS PHP server calls the PSP.
 */
public final class PixClient {
    private static final int MAX_RESPONSE_BYTES = 512 * 1024;
    private final String baseUrl;

    public PixClient(String baseUrl) { this.baseUrl = baseUrl; }

    public static final class PixResponse {
        public final String paymentId;
        public final String status;
        public final String qrText;
        public final String qrBase64;
        public PixResponse(String paymentId, String status, String qrText, String qrBase64) {
            this.paymentId = paymentId;
            this.status = status;
            this.qrText = qrText;
            this.qrBase64 = qrBase64;
        }
    }

    public PixResponse create(String amountPtBr) throws Exception {
        JSONObject data = new JSONObject();
        data.put("valor", amountPtBr);
        data.put("descricao", "Venda MF360");
        JSONObject answer = call("POST", "api/criar_pix.php", data);
        String id = answer.optString("payment_id", "");
        if (!id.matches("[0-9]{1,20}")) {
            throw new IllegalStateException("A API não retornou um ID de pagamento válido.");
        }
        String qrText = answer.optString("qr_code", "");
        String qrBase64 = answer.optString("qr_code_base64", "");
        if (qrText.isEmpty() && qrBase64.isEmpty()) {
            throw new IllegalStateException("Servidor não retornou o código Pix.");
        }
        return new PixResponse(id, answer.optString("status", "pendente"), qrText, qrBase64);
    }

    public String status(String paymentId) throws Exception {
        if (paymentId == null || !paymentId.matches("[0-9]{1,20}")) {
            throw new IllegalArgumentException("ID do pagamento inválido.");
        }
        JSONObject answer = call("GET", "api/status.php?payment_id=" + paymentId, null);
        return answer.optString("status", "pendente");
    }

    private JSONObject call(String method, String path, JSONObject body) throws Exception {
        HttpsURLConnection connection = (HttpsURLConnection) new URL(baseUrl + path).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setRequestMethod(method);
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(15000);
        connection.setRequestProperty("Accept", "application/json");
        if (body != null) {
            byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(data.length);
            try (OutputStream output = connection.getOutputStream()) { output.write(data); }
        }
        try {
            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 400
                ? connection.getInputStream() : connection.getErrorStream();
            if (stream == null) throw new IllegalStateException("Servidor sem resposta.");
            byte[] bytes = readBounded(stream);
            JSONObject answer;
            try {
                answer = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
            } catch (JSONException e) {
                throw new IllegalStateException("Resposta inválida do servidor PHP.");
            }
            if (code < 200 || code >= 300 || !answer.optBoolean("ok", false)) {
                String msg = answer.optString("message", "Erro no processamento Pix.");
                throw new IllegalStateException(msg.length() > 180 ? msg.substring(0, 180) : msg);
            }
            return answer;
        } finally {
            connection.disconnect();
        }
    }

    private static byte[] readBounded(InputStream stream) throws Exception {
        try (InputStream input = stream; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int length;
            while ((length = input.read(buffer)) != -1) {
                if (output.size() + length > MAX_RESPONSE_BYTES) {
                    throw new IllegalStateException("Resposta do servidor acima do limite.");
                }
                output.write(buffer, 0, length);
            }
            return output.toByteArray();
        }
    }
}
