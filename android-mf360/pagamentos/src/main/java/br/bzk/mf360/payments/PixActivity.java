package br.bzk.mf360.payments;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.Base64;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import br.bzk.mf360.core.WebEndpointPolicy;

/** Real Pix QR flow uses the merchant's existing HTTPS PHP backend. */
public final class PixActivity extends Activity {
    private static final String PREFS = "maquininha_merchant_settings";
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private EditText backend;
    private EditText amount;
    private TextView status;
    private TextView copyText;
    private ImageView qrImage;
    private Button generate;
    private Button refresh;
    private Button copy;
    private PixClient client;
    private String paymentId;
    private String qrCode;
    private boolean checking;
    private boolean pending;
    private final Runnable poll = this::refreshStatus;

    @Override public void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(24, 28, 24, 28);
        TextView title = new TextView(this);
        title.setText("Pix · Maquininha Web");
        title.setTextSize(22);
        column.addView(title);

        TextView description = new TextView(this);
        description.setText("Use a URL HTTPS onde o PHP está instalado. O pagamento é confirmado pelo Mercado Pago no servidor, nunca apenas pelo QR exibido.");
        description.setPadding(0, 14, 0, 20);
        column.addView(description);

        backend = new EditText(this);
        backend.setHint("https://seu-dominio.com/maquininha/");
        backend.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        SharedPreferences settings = getSharedPreferences(PREFS, MODE_PRIVATE);
        backend.setText(settings.getString("php_url", ""));
        column.addView(backend);

        amount = new EditText(this);
        amount.setHint("Valor em BRL: ex. 12,50");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amount.setText(getIntent().getStringExtra("valor"));
        column.addView(amount);

        generate = new Button(this);
        generate.setText("Gerar Pix");
        generate.setOnClickListener(v -> generatePix());
        column.addView(generate);

        refresh = new Button(this);
        refresh.setText("Consultar confirmação");
        refresh.setEnabled(false);
        refresh.setOnClickListener(v -> refreshStatus());
        column.addView(refresh);

        status = new TextView(this);
        status.setPadding(0, 18, 0, 10);
        status.setText("Nenhum Pix emitido nesta sessão.");
        status.setTextSize(17);
        column.addView(status);

        qrImage = new ImageView(this);
        qrImage.setAdjustViewBounds(true);
        qrImage.setMaxHeight(380);
        qrImage.setVisibility(View.GONE);
        column.addView(qrImage);

        copyText = new TextView(this);
        copyText.setTextIsSelectable(true);
        copyText.setPadding(0, 12, 0, 12);
        column.addView(copyText);

        copy = new Button(this);
        copy.setText("Copiar código Pix");
        copy.setEnabled(false);
        copy.setOnClickListener(v -> {
            if (qrCode != null && !qrCode.isEmpty()) {
                ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                manager.setPrimaryClip(ClipData.newPlainText("Pix copia e cola", qrCode));
                status.setText("Código Pix copiado. Aguarde a confirmação do pagamento.");
            }
        });
        column.addView(copy);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(column);
        setContentView(scroll);
    }

    private void generatePix() {
        if (checking) return;
        final String baseUrl;
        final String value;
        try {
            baseUrl = WebEndpointPolicy.baseUrl(backend.getText().toString());
            BigDecimal number = new BigDecimal(amount.getText().toString().trim().replace(',', '.'))
                .setScale(2, RoundingMode.UNNECESSARY);
            if (number.signum() <= 0 || number.compareTo(new BigDecimal("9999999.99")) > 0) {
                throw new IllegalArgumentException("Valor Pix fora do limite.");
            }
            value = number.toPlainString().replace('.', ',');
        } catch (Exception e) {
            status.setText("Confira a URL HTTPS do PHP e o valor informado.");
            return;
        }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("php_url", baseUrl).apply();
        handler.removeCallbacks(poll);
        pending = false;
        paymentId = null;
        qrCode = null;
        qrImage.setVisibility(View.GONE);
        copyText.setText("");
        copy.setEnabled(false);
        refresh.setEnabled(false);
        client = new PixClient(baseUrl);
        generate.setEnabled(false);
        status.setText("Solicitando Pix ao servidor...");
        worker.execute(() -> {
            try {
                PixClient.PixResponse response = client.create(value);
                runOnUiThread(() -> showPix(response));
            } catch (Exception e) {
                runOnUiThread(() -> {
                    status.setText("Falha ao gerar Pix: " + safeError(e));
                    generate.setEnabled(true);
                });
            }
        });
    }

    private void showPix(PixClient.PixResponse response) {
        paymentId = response.paymentId;
        pending = true;
        generate.setEnabled(true);
        refresh.setEnabled(true);
        qrCode = response.qrText;
        if (qrCode != null && !qrCode.isEmpty()) {
            copyText.setText(qrCode);
            copy.setEnabled(true);
        }
        if (response.qrBase64 != null && response.qrBase64.length() < 300000) {
            try {
                byte[] bytes = Base64.decode(response.qrBase64, Base64.DEFAULT);
                Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (bitmap != null) {
                    qrImage.setImageBitmap(bitmap);
                    qrImage.setVisibility(View.VISIBLE);
                }
            } catch (IllegalArgumentException ignored) { /* QR texto continua disponível */ }
        }
        showStatus(response.status);
    }

    private void showStatus(String value) {
        String normalized = value == null ? "pendente" : value.toLowerCase(java.util.Locale.ROOT);
        if (!"aprovado".equals(normalized) && !"recusado".equals(normalized)
            && !"cancelado".equals(normalized) && !"estornado".equals(normalized)
            && !"erro".equals(normalized) && !"pendente".equals(normalized)
            && !"iniciado".equals(normalized)) {
            normalized = "pendente";
        }
        if ("aprovado".equals(normalized)) {
            pending = false;
            status.setText("Pix aprovado pelo processador. ID: " + paymentId);
        } else if ("recusado".equals(normalized) || "cancelado".equals(normalized)
            || "estornado".equals(normalized) || "erro".equals(normalized)) {
            pending = false;
            status.setText("Pix encerrado com status: " + normalized);
        } else {
            status.setText("Pix " + normalized + ". Aguarde o pagamento do cliente.");
            schedulePoll();
        }
    }

    private void schedulePoll() {
        handler.removeCallbacks(poll);
        if (pending) handler.postDelayed(poll, 5000);
    }

    private void refreshStatus() {
        if (checking || client == null || paymentId == null || !pending) return;
        handler.removeCallbacks(poll);
        checking = true;
        refresh.setEnabled(false);
        final String lookup = paymentId;
        final PixClient service = client;
        worker.execute(() -> {
            try {
                String state = service.status(lookup);
                runOnUiThread(() -> {
                    checking = false;
                    refresh.setEnabled(true);
                    if (lookup.equals(paymentId)) showStatus(state);
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    checking = false;
                    refresh.setEnabled(true);
                    status.setText("Consulta indisponível: " + safeError(error));
                    schedulePoll();
                });
            }
        });
    }

    private static String safeError(Exception error) {
        String msg = error.getMessage();
        return msg == null || msg.isEmpty() ? "erro de rede ou servidor" : msg.substring(0, Math.min(180, msg.length()));
    }

    @Override protected void onStop() {
        handler.removeCallbacks(poll);
        super.onStop();
    }

    @Override protected void onStart() {
        super.onStart();
        if (pending) schedulePoll();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(poll);
        worker.shutdownNow();
        super.onDestroy();
    }
}
