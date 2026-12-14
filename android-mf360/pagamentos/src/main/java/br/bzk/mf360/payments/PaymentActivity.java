package br.bzk.mf360.payments;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.graphics.Color;
import android.nfc.NfcAdapter;
import android.os.Build;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;
import br.bzk.mf360.core.PaymentEngine;

/** UI standalone. Card hardware must remain controlled by a certified payment SDK. */
public final class PaymentActivity extends Activity {
    private final PaymentEngine engine = new PaymentEngine(null);
    private EditText amount;
    private Spinner method;
    private Spinner currency;
    private TextView status;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(25, 30, 25, 25);
        layout.setBackgroundColor(Color.WHITE);
        TextView title = new TextView(this);
        title.setText("Bzk Pagamentos · MF360");
        title.setTextSize(22);
        title.setTextColor(Color.rgb(10, 46, 79));
        layout.addView(title);
        TextView caution = new TextView(this);
        caution.setText("Preparado para integração. Nenhuma cobrança real está habilitada sem adquirente e homologação.");
        caution.setPadding(0, 20, 0, 20);
        layout.addView(caution);
        TextView diagnostic = new TextView(this);
        diagnostic.setText(deviceDiagnostic());
        diagnostic.setTextSize(13);
        diagnostic.setTextColor(Color.DKGRAY);
        diagnostic.setPadding(0, 0, 0, 16);
        layout.addView(diagnostic);
        amount = new EditText(this);
        amount.setHint("Valor (ex.: 12,50)");
        amount.setInputType(8194); // TYPE_CLASS_NUMBER | TYPE_NUMBER_FLAG_DECIMAL
        layout.addView(amount);
        currency = spinner(new String[]{"BRL", "PYG"});
        layout.addView(currency);
        method = spinner(new String[]{"Pix QR", "Aproximação", "Chip", "Tarja magnética"});
        layout.addView(method);
        Button request = new Button(this);
        request.setText("Verificar cobrança");
        request.setOnClickListener(v -> requestPayment());
        layout.addView(request);
        status = new TextView(this);
        status.setText("Aguardando configuração do processador homologado.");
        status.setTextSize(16);
        status.setPadding(0, 25, 0, 0);
        status.setTextColor(Color.DKGRAY);
        layout.addView(status);
        ScrollView page = new ScrollView(this);
        page.setFillViewport(true);
        page.addView(layout);
        setContentView(page);
    }

    private Spinner spinner(String[] values) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, values);
        s.setAdapter(adapter);
        return s;
    }

    private String deviceDiagnostic() {
        NfcAdapter nfc = NfcAdapter.getDefaultAdapter(this);
        String state = nfc == null ? "sem interface NFC Android pública"
            : nfc.isEnabled() ? "NFC Android ativo" : "NFC Android desativado";
        return "Dispositivo: " + Build.MANUFACTURER + " " + Build.MODEL
            + "\nAndroid: " + Build.VERSION.RELEASE
            + "\nLeitor: " + state
            + "\nLeitor seguro EMV (chip/aproximação/tarja): SDK de adquirência não configurado.";
    }

    private void requestPayment() {
        try {
            BigDecimal value = new BigDecimal(amount.getText().toString().replace(',', '.'));
            String unit = currency.getSelectedItem().toString();
            long cents = value.movePointRight("PYG".equals(unit) ? 0 : 2)
                .setScale(0, RoundingMode.UNNECESSARY).longValueExact();
            PaymentEngine.Method chosen = PaymentEngine.Method.values()[method.getSelectedItemPosition()];
            if (chosen == PaymentEngine.Method.PIX) {
                if (!"BRL".equals(unit)) {
                    status.setText("Pix BRL: selecione BRL. O PHP atual não está configurado para Pix em PYG.");
                    return;
                }
                Intent openPix = new Intent(this, PixActivity.class);
                openPix.putExtra("valor", value.setScale(2).toPlainString().replace('.', ','));
                startActivity(openPix);
                return;
            }
            String reference = UUID.randomUUID().toString().replace("-", "");
            PaymentEngine.PaymentRequest request = new PaymentEngine.PaymentRequest(cents, unit, chosen, reference);
            PaymentEngine.PaymentResult result = engine.initiate(request);
            status.setText(result.state().name() + ": " + result.message());
        } catch (Exception e) {
            status.setText("Entrada inválida: confira valor e moeda.");
        }
    }
}
