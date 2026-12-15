
package com.mix67.pontesmart2;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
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

  @Override
  protected void onCreate(Bundle s) {
    super.onCreate(s);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setGravity(Gravity.CENTER_HORIZONTAL);
    root.setBackgroundColor(Color.parseColor("#0F172A"));
    root.setPadding(32, 48, 32, 32);

    WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
    String ip = Formatter.formatIpAddress(wm.getConnectionInfo().getIpAddress());

    tvInfo = new TextView(this);
    tvInfo.setText("PONTE 67MIX ATIVA  •  http://" + ip + ":8766");
    tvInfo.setTextColor(Color.parseColor("#4ADE80"));
    tvInfo.setTextSize(14);
    tvInfo.setGravity(Gravity.CENTER);
    root.addView(tvInfo);

    tvStatus = new TextView(this);
    tvStatus.setText("\nINICIALIZANDO LEITOR PAGBANK...");
    tvStatus.setTextColor(Color.WHITE);
    tvStatus.setTextSize(22);
    tvStatus.setGravity(Gravity.CENTER);
    tvStatus.setPadding(16, 40, 16, 30);
    root.addView(tvStatus);

    ivQr = new ImageView(this);
    ivQr.setLayoutParams(new LinearLayout.LayoutParams(420, 420));
    ivQr.setVisibility(View.GONE);
    root.addView(ivQr);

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

    new Thread(() -> {
      try {
        PlugPagInitializationResult initRes = plugPag.initializeAndActivatePinpad(
            new PlugPagActivationData("749879")
        );
        if (initRes.getResult() == PlugPag.RET_OK) {
          mostrarTela("\nLEITOR PRONTO!\nAGUARDANDO VENDA NO CAIXA...", null);
        } else {
          mostrarTela("\nAVISO: " + initRes.getErrorMessage() + "\n\nAGUARDANDO VENDA...", null);
        }
      } catch (Exception e) {
        mostrarTela("\nAGUARDANDO VENDA NO CAIXA...", null);
      }
    }).start();

    try {
      server = new BridgeServer();
      server.start();
    } catch (Exception e) {
      tvStatus.setText("Erro servidor: " + e.getMessage());
    }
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
            mostrarTela("GERANDO PIX...\n" + valorStr, null);
          } else if (m.contains("DEB")) {
            type = PlugPag.TYPE_DEBITO;
            mostrarTela("DÉBITO  •  " + valorStr + "\n\nAPROXIME OU INSIRA O CARTÃO", null);
          } else {
            mostrarTela("CRÉDITO  •  " + valorStr + "\n\nAPROXIME OU INSIRA O CARTÃO", null);
          }

          PlugPagPaymentData data = new PlugPagPaymentData(
              type, amount, PlugPag.INSTALLMENT_TYPE_A_VISTA, 1, ref, true, false, false
          );
          PlugPagTransactionResult res = plugPag.doPayment(data);

          if (res.getResult() == PlugPag.RET_OK) {
            mostrarTela("PAGAMENTO APROVADO!\n" + valorStr + "\n\nAGUARDANDO PRÓXIMA VENDA...", null);
            return cors(newFixedLengthResponse(Response.Status.OK, "application/json", "{\"status\":\"PAID\",\"success\":true}"));
          } else {
            mostrarTela("NÃO CONCLUÍDO:\n" + res.getMessage() + "\n\nAGUARDANDO VENDA...", null);
            return cors(newFixedLengthResponse(Response.Status.OK, "application/json", "{\"status\":\"ERROR\",\"message\":\"" + res.getMessage() + "\"}"));
          }
        } catch (Exception e) {
          mostrarTela("FALHA: " + e.getMessage(), null);
          return cors(newFixedLengthResponse(Response.Status.OK, "application/json", "{\"status\":\"ERROR\",\"message\":\"" + e.getMessage() + "\"}"));
        }
      }
      return cors(newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not found"));
    }
  }
}
