
package com.mix67.pontesmart2;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.text.*;
import android.text.format.Formatter;
import android.text.style.ForegroundColorSpan;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import br.com.uol.pagseguro.plugpagservice.wrapper.*;
import fi.iki.elonen.NanoHTTPD;
import org.json.JSONObject;
import java.util.*;

public class MainActivity extends AppCompatActivity {
  PlugPag plugPag;
  BridgeServer server;
  TextView tvStatus;

  GradientDrawable card(String bg, String bd, int r) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(Color.parseColor(bg));
    g.setCornerRadius(r);
    if (bd != null) g.setStroke(3, Color.parseColor(bd));
    return g;
  }

  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setGravity(Gravity.CENTER_HORIZONTAL);
    root.setBackgroundColor(Color.parseColor("#090D16"));
    root.setPadding(28, 32, 28, 28);

    TextView logo = new TextView(this);
    SpannableString sp = new SpannableString("67Mix");
    sp.setSpan(new ForegroundColorSpan(Color.parseColor("#EF4444")), 0, 2, 0);
    sp.setSpan(new ForegroundColorSpan(Color.parseColor("#FACC15")), 2, 5, 0);
    logo.setText(sp);
    logo.setTextSize(44);
    logo.setTypeface(null, Typeface.BOLD_ITALIC);
    logo.setGravity(Gravity.CENTER);
    root.addView(logo);

    TextView sub = new TextView(this);
    sub.setText("Seu mercado pertinho de Voce");
    sub.setTextColor(Color.WHITE);
    sub.setTextSize(14);
    sub.setGravity(Gravity.CENTER);
    sub.setPadding(0, 0, 0, 12);
    root.addView(sub);

    View line = new View(this);
    line.setBackgroundColor(Color.parseColor("#4ADE80"));
    LinearLayout.LayoutParams lpl = new LinearLayout.LayoutParams(-1, 4);
    lpl.setMargins(16, 0, 16, 14);
    line.setLayoutParams(lpl);
    root.addView(line);

    WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
    String ip = Formatter.formatIpAddress(wm.getConnectionInfo().getIpAddress());
    TextView info = new TextView(this);
    info.setText("PONTE ATIVA  -  http://" + ip + ":8766");
    info.setTextColor(Color.parseColor("#4ADE80"));
    info.setTextSize(13);
    info.setTypeface(null, Typeface.BOLD);
    info.setGravity(Gravity.CENTER);
    root.addView(info);

    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setGravity(Gravity.CENTER);
    box.setBackground(card("#111827", "#4ADE80", 24));
    box.setPadding(24, 32, 24, 32);
    LinearLayout.LayoutParams lpc = new LinearLayout.LayoutParams(-1, 0, 1f);
    lpc.setMargins(0, 18, 0, 18);
    box.setLayoutParams(lpc);

    tvStatus = new TextView(this);
    tvStatus.setText("INICIALIZANDO LEITOR...");
    tvStatus.setTextColor(Color.WHITE);
    tvStatus.setTextSize(21);
    tvStatus.setTypeface(null, Typeface.BOLD);
    tvStatus.setGravity(Gravity.CENTER);
    box.addView(tvStatus);
    root.addView(box);

    Button b1 = new Button(this);
    b1.setText("CANCELAR COBRANCA");
    b1.setTextColor(Color.WHITE);
    b1.setTypeface(null, Typeface.BOLD);
    b1.setBackground(card("#DC2626", "#F87171", 18));
    b1.setTextSize(16);
    b1.setPadding(20, 22, 20, 22);
    LinearLayout.LayoutParams lpb = new LinearLayout.LayoutParams(-1, -2);
    lpb.setMargins(0, 0, 0, 14);
    b1.setLayoutParams(lpb);
    b1.setOnClickListener(new View.OnClickListener() {
      public void onClick(View v) {
        setMsg("CANCELANDO...");
        new Thread(new Runnable() {
          public void run() {
            try { plugPag.abort(); } catch (Exception e) {}
            setMsg("CANCELADO\nAGUARDANDO VENDA...");
          }
        }).start();
      }
    });
    root.addView(b1);

    Button b2 = new Button(this);
    b2.setText("DESTRAVAR / LIMPAR TELA");
    b2.setTextColor(Color.WHITE);
    b2.setTypeface(null, Typeface.BOLD);
    b2.setBackground(card("#1E293B", "#38BDF8", 18));
    b2.setTextSize(15);
    b2.setPadding(20, 18, 20, 18);
    b2.setOnClickListener(new View.OnClickListener() {
      public void onClick(View v) {
        setMsg("DESTRAVANDO...");
        init();
      }
    });
    root.addView(b2);

    setContentView(root);
    plugPag = new PlugPag(getApplicationContext());
    plugPag.setEventListener(new PlugPagEventListener() {
      public void onEvent(PlugPagEventData d) {
        String m = d.getCustomMessage();
        if (m != null && !m.isEmpty()) setMsg(m);
        if (d.getEventCode() == PlugPagEventData.EVENT_CODE_DIGIT_PASSWORD) setMsg("DIGITE SUA SENHA\nE APERTE VERDE");
        else if (d.getEventCode() == PlugPagEventData.EVENT_CODE_WAITING_CARD) setMsg("APROXIME OU INSIRA\nO CARTAO");
      }
    });
    init();
    try { server = new BridgeServer(); server.start(); } catch (Exception e) { setMsg("Erro: " + e.getMessage()); }
  }

  void init() {
    new Thread(new Runnable() {
      public void run() {
        try {
          try { plugPag.abort(); } catch (Exception e) {}
          PlugPagInitializationResult r = plugPag.initializeAndActivatePinpad(new PlugPagActivationData("749879"));
          if (r.getResult() == PlugPag.RET_OK) setMsg("LEITOR PRONTO!\nAGUARDANDO VENDA...");
          else setMsg("AVISO: " + r.getErrorMessage() + "\nAGUARDANDO VENDA...");
        } catch (Exception e) { setMsg("AGUARDANDO VENDA..."); }
      }
    }).start();
  }

  void setMsg(final String t) {
    runOnUiThread(new Runnable() {
      public void run() { tvStatus.setText(t); }
    });
  }

  @Override
  protected void onDestroy() {
    if (server != null) server.stop();
    super.onDestroy();
  }

  class BridgeServer extends NanoHTTPD {
    BridgeServer() { super(8766); }
    Response cors(Response r) {
      r.addHeader("Access-Control-Allow-Origin", "*");
      r.addHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
      r.addHeader("Access-Control-Allow-Headers", "Content-Type");
      return r;
    }
    String j(int st, String msg) {
      try {
        JSONObject o = new JSONObject();
        o.put("status", st == 1 ? "PAID" : (st == 0 ? "ok" : "ERROR"));
        o.put("success", st == 1);
        if (msg != null) o.put("message", msg);
        return o.toString();
      } catch (Exception e) { return "{}"; }
    }
    @Override
    public Response serve(IHTTPSession s) {
      if (Method.OPTIONS.equals(s.getMethod())) return cors(newFixedLengthResponse(Response.Status.OK, "text/plain", ""));
      if ("/status".equals(s.getUri())) return cors(newFixedLengthResponse(Response.Status.OK, "application/json", j(0, null)));
      if ("/pay".equals(s.getUri()) && Method.POST.equals(s.getMethod())) {
        try {
          Map<String, String> f = new HashMap<>();
          s.parseBody(f);
          JSONObject q = new JSONObject(f.get("postData"));
          int amt = q.getInt("amount");
          String m = q.optString("method", "CREDITO").toUpperCase();
          String ref = q.optString("reference", "67MIX").replaceAll("[^a-zA-Z0-9]", "");
          if (ref.length() > 10) ref = ref.substring(0, 10);
          String vs = String.format("R$ %.2f", amt / 100.0).replace('.', ',');
          int tp = m.contains("PIX") ? PlugPag.TYPE_PIX : (m.contains("DEB") ? PlugPag.TYPE_DEBITO : PlugPag.TYPE_CREDITO);
          setMsg((m.contains("PIX") ? "PIX  -  " : (m.contains("DEB") ? "DEBITO  -  " : "CREDITO  -  ")) + vs + "\n\nAPROXIME OU INSIRA O CARTAO");
          PlugPagTransactionResult res = plugPag.doPayment(new PlugPagPaymentData(tp, amt, PlugPag.INSTALLMENT_TYPE_A_VISTA, 1, ref, true, false, false));
          if (res.getResult() == PlugPag.RET_OK) {
            setMsg("PAGAMENTO APROVADO!\n" + vs + "\n\nAGUARDANDO PROXIMA VENDA...");
            return cors(newFixedLengthResponse(Response.Status.OK, "application/json", j(1, null)));
          } else {
            setMsg("NAO CONCLUIDO:\n" + res.getMessage() + "\n\nAGUARDANDO VENDA...");
            return cors(newFixedLengthResponse(Response.Status.OK, "application/json", j(-2, res.getMessage())));
          }
        } catch (Exception e) {
          setMsg("FALHA: " + e.getMessage());
          return cors(newFixedLengthResponse(Response.Status.OK, "application/json", j(-2, e.getMessage())));
        }
      }
      return cors(newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not found"));
    }
  }
}
