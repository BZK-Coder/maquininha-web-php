package br.bzk.mf360.core;

/** Only an acquirer's certified implementation can approve a real payment. */
public final class PaymentEngine {
    public enum Method { PIX, CONTACTLESS, CHIP, MAGSTRIPE }
    public enum State { UNAVAILABLE, PENDING, APPROVED, DECLINED }

    /** Plain Java classes: java.lang.Record is not available on older Android 10 devices. */
    public static final class PaymentRequest {
        private final long amountMinor;
        private final String currency;
        private final Method method;
        private final String reference;

        public PaymentRequest(long amountMinor, String currency, Method method, String reference) {
            if (amountMinor <= 0 || amountMinor > 999_999_999L) throw new IllegalArgumentException("Valor inválido");
            if (!"BRL".equals(currency) && !"PYG".equals(currency)) throw new IllegalArgumentException("Moeda inválida");
            if (method == null) throw new IllegalArgumentException("Método obrigatório");
            if (reference == null || !reference.matches("[A-Za-z0-9_-]{8,64}")) throw new IllegalArgumentException("Referência inválida");
            this.amountMinor = amountMinor;
            this.currency = currency;
            this.method = method;
            this.reference = reference;
        }
        public long amountMinor() { return amountMinor; }
        public String currency() { return currency; }
        public Method method() { return method; }
        public String reference() { return reference; }
    }

    public static final class PaymentResult {
        private final State state;
        private final String message;
        private final String acquirerReference;

        public PaymentResult(State state, String message, String acquirerReference) {
            if (state == null) throw new IllegalArgumentException("Estado obrigatório");
            if (state == State.APPROVED && (acquirerReference == null || acquirerReference.trim().isEmpty())) {
                throw new IllegalArgumentException("Aprovação exige referência da adquirente");
            }
            this.state = state;
            this.message = message == null ? "" : message;
            this.acquirerReference = acquirerReference;
        }
        public State state() { return state; }
        public String message() { return message; }
        public String acquirerReference() { return acquirerReference; }
    }

    /** Implement only against a certified acquirer's approved MF360 SDK. */
    public interface CertifiedProcessor {
        boolean isReady();
        PaymentResult initiate(PaymentRequest request);
    }

    private final CertifiedProcessor processor;

    public PaymentEngine(CertifiedProcessor processor) {
        this.processor = processor;
    }

    public PaymentResult initiate(PaymentRequest request) {
        if (request == null) throw new IllegalArgumentException("Cobrança obrigatória");
        if (processor == null || !processor.isReady()) {
            return new PaymentResult(State.UNAVAILABLE,
                "Sem adquirente homologada: cobrança não realizada.", null);
        }
        PaymentResult response = processor.initiate(request);
        if (response == null) throw new IllegalStateException("Resposta inválida do processador");
        return response;
    }
}
