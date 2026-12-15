
package com.mix67.pontesmart2;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import br.com.uol.pagseguro.plugpagservice.wrapper.PlugPag;
import br.com.uol.pagseguro.plugpagservice.wrapper.PlugPagActivationData;
import br.com.uol.pagseguro.plugpagservice.wrapper.PlugPagEventData;
import br.com.uol.pagseguro.plugpagservice.wrapper.PlugPagEventListener;
import br.com.uol.pagseguro.plugpagservice.wrapper.PlugPagInitializationResult;
import br.com.uol.pagseguro.plugpagservice.wrapper.PlugPagPaymentData;
import br.com.uol.pagseguro.plugpagservice.wrapper.PlugPagTransactionResult;
import fi.iki.elonen.NanoHTTPD;
import org.json.JSONObject;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity {
  private PlugPag plugPag;
  private BridgeServer server;
  private TextView tvStatus;
  private TextView tvInfo;
  private ImageView ivQr;

  private GradientDrawable criarCard(String corFundo, String corBorda, int raio) {
    GradientDrawable gd = new GradientDrawable();
    gd.setColor(Color.parseColor(corFundo));
    gd.setCornerRadius(raio);
    if (corBorda != null) {
      gd.setStroke(3, Color.parseColor(corBorda));
    }
    return gd;
  }

  @Override
  protected void onCreate(Bundle s) {
    super.onCreate(s);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setGravity(Gravity.CENTER_HORIZONTAL);
    root.setBackgroundColor(Color.parseColor("#090D16"));
    root.setPadding(28, 32, 28, 28);

    ImageView ivLogo = new ImageView(this);
    ivLogo.setImageResource(R.drawable.logo_67mix);
    ivLogo.setScaleType(ImageView.ScaleType.FIT_CENTER);
    LinearLayout.LayoutParams lpLogo = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 150);
    lpLogo.setMargins(0, 0, 0, 12);
    ivLogo.setLayoutParams(lpLogo);
    root.addView(ivLogo);

    View linhaLunar = new View(this);
    linhaLunar.setBackgroundColor(Color.parseColor("#4ADE80"));
    LinearLayout.LayoutParams lpLinha = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 4);
    lpLinha.setMargins(16, 0, 16, 16);
    linhaLunar.setLayoutParams(lpLinha);
    root.addView(linhaLunar);

    WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
    String ip = Formatter.formatIpAddress(wm.getConnectionInfo().getIpAddress());

    tvInfo = new TextView(this);
    tvInfo.setText("PONTE ATIVA  •  http://" + ip + ":8766");
    tvInfo.setTextColor(Color.parseColor("#4ADE80"));
    tvInfo.setTextSize(13);
    tvInfo.setTypeface(null, Typeface.BOLD);
    tvInfo.setGravity(Gravity.CENTER);
    root.addView(tvInfo);

    LinearLayout cardStatus = new LinearLayout(this);
    cardStatus.setOrientation(LinearLayout.VERTICAL);
    cardStatus.setGravity(Gravity.CENTER);
    cardStatus.setBackground(criarCard("#111827", "#4ADE80", 24));
    cardStatus.setPadding(24, 36, 24, 36);
    LinearLayout.LayoutParams lpCard = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.0f);
    lpCard.setMargins(0, 20, 0, 20);
    cardStatus.setLayoutParams(lpCard);

    tvStatus = new TextView(this);
    tvStatus.setText("INICIALIZANDO LEITOR...");
    tvStatus.setTextColor(Color.WHITE);
    tvStatus.setTextSize(22);
    tvStatus.setTypeface(null, Typeface.BOLD);
    tvStatus.setGravity(Gravity.CENTER);
    cardStatus.addView(tvStatus);

    ivQr = new ImageView(this);
    LinearLayout.LayoutParams lpQr = new LinearLayout.LayoutParams(320, 320);
    lpQr.setMargins(0, 16, 0, 0);
    ivQr.setLayoutParams(lpQr);
    ivQr.setVisibility(View.GONE);
    cardStatus.addView(ivQr);

    root.addView(cardStatus);

    Button btnCancelar = new Button(this);
    btnCancelar.setText("✖   CANCELAR COBRANÇA");
    btnCancelar.setTextColor(Color.WHITE);
    btnCancelar.setTypeface(null, Typeface.BOLD);
    btnCancelar.setBackground(criarCard("#DC2626", "#F87171", 18));
    btnCancelar.setTextSize(16);
    btnCancelar.setPadding(20, 22, 20, 22);
    LinearLayout.LayoutParams lpBtn1 = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    lpBtn1.setMargins(0, 0, 0, 14);
    btnCancelar.setLayoutParams(lpBtn1);
    btnCancelar.setOnClickListener(v -> {
      mostrarTela("CANCELANDO OPERAÇÃO...", null);
      new Thread(() -> {
        try { plugPag.abort(); } catch (Exception ignored) {}
        mostrarTela("OPERAÇÃO CANCELADA\n\nAGUARDANDO VENDA NO CAIXA...", null);
      }).start();
    });
    root.addView(btnCancelar);

    Button btnReiniciar = new Button(this);
    btnReiniciar.setText("↻   DESTRAVAR / LIMPAR TELA");
    btnReiniciar.setTextColor(Color.parseColor("#E2E8F0"));
    btnReiniciar.setTypeface(null, Typeface.BOLD);
    btnReiniciar.setBackground(criarCard("#1E293B", "#38BDF8", 18));
    btnReiniciar.setTextSize(15);
    btnReiniciar.setPadding(20, 18, 20, 18);
    btnReiniciar.setLayoutParams(new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    btnReiniciar.setOnClickListener(v -> {
      mostrarTela("DESTRAVANDO LEITOR...", null);
      iniciarLeitor();
    });
    root.addView(btnReiniciar);

    setContentView(root);

    plugPag = new PlugPag(getApplicationContext());
    plugPag.setEventListener(new PlugPagEventListener() {
      @Override
      public void onEvent(PlugPagEventData data) {
        runOnUiThread(() -> {
          if (data.getCustomMessage() != null && !data.getCustomMessage().isEmpty()) {
            tvStatus.setText(data.getCustomMessage());
          }
          if (data.getEventCode() == PlugPagEventData.EVENT_CODE_DIGIT_PASSWORD) {
            tvStatus.setText("DIGITE SUA SENHA\nE APERTE O BOTÃO VERDE");
          } else if (data.getEventCode() == PlugPagEventData.EVENT_CODE_WAITING_CARD) {
            tvStatus.setText("APROXIME OU INSIRA\nO CARTÃO NA MAQUININHA");
          } else if (data.getEventCode() == PlugPagEventData.EVENT_CODE_WAITING_REMOVE_CARD) {
            tvStatus.setText("RETIRE O CARTÃO");
          }
        });
      }
    });

    iniciarLeitor();

    try {
      server = new BridgeServer();
      server.start();
    } catch (Exception e) {
      tvStatus.setText("Erro servidor: " + e.getMessage());
    }
  }

  private void iniciarLeitor() {
    new Thread(() -> {
      try {
        try { plugPag.abort(); } catch (Exception ignored) {}
        PlugPagInitializationResult initRes = plugPag.initializeAndActivatePinpad(
            new PlugPagActivationData("749879")
        );
        if (initRes.getResult() == PlugPag.RET_OK) {
          mostrarTela("LEITOR PRONTO!\n\nAGUARDANDO VENDA NO CAIXA...", null);
        } else {
          mostrarTela("AVISO: " + initRes.getErrorMessage() + "\n\nAGUARDANDO VENDA...", null);
        }
      } catch (Exception e) {
        mostrarTela("AGUARDANDO VENDA NO CAIXA...", null);
      }
    }).start();
  }

  private void mostrarTela(String texto, Bitmap qr) {
    runOnUiThread(() -> {
      tvStatus.setText(texto);
      if (qr != null) {
        ivQr.setImageBitmap(qr);
        ivQr.setVisibility(View.VISIBLE);
      } else {
        ivQr.setVisibility(View.GONE);
      }
    });
  }

  @Override
  protected void onDestroy() {
    if (server != null) server.stop();
    super.onDestroy();
  }

  class BridgeServer extends NanoHTTPD {
    BridgeServer() {
      super(8766);
    }

    private Response cors(Response r) {
      r.addHeader("Access-Control-Allow-Origin", "*");
      r.addHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
      r.addHeader("Access-Control-Allow-Headers", "Content-Type");
      return r;
    }

    @Override
    public Response serve(IHTTPSession session) {
      if (Method.OPTIONS.equals(session.getMethod())) {
        return cors(newFixedLengthResponse(Response.Status.OK, "text/plain", ""));
      }
      String uri = session.getUri();
      if ("/status".equals(uri)) {
        return cors(newFixedLengthResponse(Response.Status.OK, "application/json", "{\"status\":\"ok\"}"));
      }
      if ("/pay".equals(uri) && Method.POST.equals(session.getMethod())) {
        try {
          Map<String, String> files = new HashMap<>();
          session.parseBody(files);
          JSONObject json = new JSONObject(files.get("postData"));
          int amount = json.getInt("amount");
          String m = json.optString("method", "CREDITO").toUpperCase();
          String ref = json.optString("reference", "67MIX").replaceAll("[^a-zA-Z0-9]", "");
          if (ref.length() > 10) ref = ref.substring(0, 10);

          String valorStr = String.format("R$ %.2f", amount / 100.0).replace('.', ',');
          int type = PlugPag.TYPE_CREDITO;
          if (m.contains("PIX")) {
            type = PlugPag.TYPE_PIX;
            mostrarTela("PAGAMENTO VIA PIX\n" + valorStr + "\n\nAGUARDANDO PAGAMENTO...", null);
          } else if (m.contains("DEB")) {
            type = PlugPag.TYPE_DEBITO;
            mostrarTela("DÉBITO  •  " + valorStr + "\n\nAPROXIME OU INSIRA O CARTÃO", null);
          } else {
            mostrarTela("CRÉDITO  •  " + valorStr + "\n\nAPROXIME OU INSIRA O CARTÃO", null);
          }

          PlugPagPaymentData data = new PlugPagPaymentData(
              type, amount, PlugPag.INSTALLMENT_TYPE_A_VISTA, 1, ref, true, false, false
          );
