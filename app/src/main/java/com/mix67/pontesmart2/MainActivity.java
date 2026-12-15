
package com.mix67.pontesmart2;

import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.text.format.Formatter;
import android.view.WindowManager;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import br.com.uol.pagseguro.plugpagservice.wrapper.PlugPag;
import br.com.uol.pagseguro.plugpagservice.wrapper.PlugPagPaymentData;
import br.com.uol.pagseguro.plugpagservice.wrapper.PlugPagTransactionResult;
import fi.iki.elonen.NanoHTTPD;
import org.json.JSONObject;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity {
  private PlugPag plugPag;
  private BridgeServer server;
  private TextView tv;

  @Override
  protected void onCreate(Bundle s) {
    super.onCreate(s);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    tv = new TextView(this);
    tv.setTextSize(18);
    tv.setPadding(36, 50, 36, 36);
    WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
    String ip = Formatter.formatIpAddress(wm.getConnectionInfo().getIpAddress());
    tv.setText("PONTE 67MIX ATIVA!\n\nDigite no 67Mix:\nhttp://" + ip + ":8766\n\nAguardando venda...");
    setContentView(tv);
    plugPag = new PlugPag(getApplicationContext());
    try {
      server = new BridgeServer();
      server.start();
    } catch (Exception e) {
      tv.append("\nErro servidor: " + e.getMessage());
    }
  }

  private void logTela(String msg) {
    runOnUiThread(() -> tv.append("\n" + msg));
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
          String body = files.get("postData");
          JSONObject json = new JSONObject(body);
          int amount = json.getInt("amount");
          String m = json.optString("method", "CREDITO").toUpperCase();
          String ref = json.optString("reference", "67MIX").replaceAll("[^a-zA-Z0-9]", "");
          if (ref.length() > 10) ref = ref.substring(0, 10);

          logTela("Recebido: " + m + " R$ " + (amount / 100.0));

          int type = PlugPag.TYPE_CREDITO;
          if (m.contains("PIX")) type = PlugPag.TYPE_PIX;
          else if (m.contains("DEB")) type = PlugPag.TYPE_DEBITO;

          PlugPagPaymentData data = new PlugPagPaymentData(
              type, amount, PlugPag.INSTALLMENT_TYPE_A_VISTA, 1, ref, true, false, false
          );
          PlugPagTransactionResult res = plugPag.doPayment(data);
          logTela("Retorno PagBank: " + res.getResult() + " - " + res.getMessage());

          if (res.getResult() == PlugPag.RET_OK) {
            return cors(newFixedLengthResponse(Response.Status.OK, "application/json", "{\"status\":\"PAID\",\"success\":true}"));
          } else {
            return cors(newFixedLengthResponse(Response.Status.OK, "application/json", "{\"status\":\"ERROR\",\"message\":\"" + res.getMessage() + "\"}"));
          }
        } catch (Exception e) {
          logTela("Falha: " + e.getMessage());
          return cors(newFixedLengthResponse(Response.Status.OK, "application/json", "{\"status\":\"ERROR\",\"message\":\"" + e.getMessage() + "\"}"));
        }
      }
      return cors(newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not found"));
    }
  }
}
