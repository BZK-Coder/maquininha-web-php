package br.bzk.mf360.core;

/** Runs with plain JDK 17+, no Android SDK or paid services required. */
public final class VerifyPaymentEngine {
    public static void main(String[] args) {
        PaymentEngine engine = new PaymentEngine(null);
        for (PaymentEngine.Method method : PaymentEngine.Method.values()) {
            var req = new PaymentEngine.PaymentRequest(1250, "BRL", method, "teste_12345678");
            var result = engine.initiate(req);
            if (result.state() != PaymentEngine.State.UNAVAILABLE) throw new AssertionError(method);
        }
        try {
            new PaymentEngine.PaymentRequest(0, "BRL", PaymentEngine.Method.PIX, "teste_12345678");
            throw new AssertionError("Zero não recusado");
        } catch (IllegalArgumentException expected) { /* pass */ }
        try {
            new PaymentEngine.PaymentResult(PaymentEngine.State.APPROVED, "OK", null);
            throw new AssertionError("Aprovação sem comprovante não recusada");
        } catch (IllegalArgumentException expected) { /* pass */ }
        if (!"https://exemplo.com/sub/".equals(WebEndpointPolicy.baseUrl("https://exemplo.com/sub"))) {
            throw new AssertionError("Normalização da URL Pix");
        }
        for (String url : new String[]{"http://exemplo.com", "https://user:pass@exemplo.com",
            "https://exemplo.com/?token=abc", "https://exemplo.com:9999/"}) {
            try {
                WebEndpointPolicy.baseUrl(url);
                throw new AssertionError("URL não recusada: " + url);
            } catch (IllegalArgumentException expected) { /* pass */ }
        }
        System.out.println("OK: cobrança segura, dados e URLs Pix validados.");
    }
}
