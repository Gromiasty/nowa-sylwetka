package pl.nowasylwetka;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** Shows the plan page and replaces it when index.html on GitHub changes. */
public class MainActivity extends Activity {
    private static final String REMOTE = "https://raw.githubusercontent.com/Gromiasty/nowa-sylwetka/main/index.html";
    private static final String PHOTOS = "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/";
    // Fixed origin, so ticked boxes survive page updates.
    private static final String ORIGIN = "https://nowasylwetka.invalid/";

    private WebView web;
    private String shown;
    private volatile boolean checking;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                String url = r.getUrl().toString();
                if (!url.startsWith(PHOTOS)) return null;
                // "Name/0.jpg" is bundled as "ex/Name_0.jpg"; unknown photos load from the network.
                try {
                    return new WebResourceResponse("image/jpeg", null,
                            getAssets().open("ex/" + url.substring(PHOTOS.length()).replace('/', '_')));
                } catch (IOException e) {
                    return null;
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl()));
                return true;
            }
        });
        setContentView(web);
        try {
            File cached = cache();
            show(read(cached.exists() ? new FileInputStream(cached) : getAssets().open("index.html")));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.evaluateJavascript("typeof draw==='function'&&draw()", null);
        if (!checking) {
            checking = true;
            new Thread(this::update).start();
        }
    }

    /** The only thing the page can ask of the phone: open the system share sheet with a text. */
    private class Bridge {
        @JavascriptInterface
        public void share(String text) {
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(send, "Udostępnij raport"));
        }
    }

    private File cache() {
        return new File(getFilesDir(), "index.html");
    }

    private void show(String html) {
        shown = html;
        web.loadDataWithBaseURL(ORIGIN, html, "text/html", "utf-8", null);
    }

    private void update() {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(REMOTE).openConnection();
            c.setUseCaches(false);
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            if (c.getResponseCode() != 200) return;
            String html = read(c.getInputStream());
            if (!html.trim().endsWith("</html>")) return;
            runOnUiThread(() -> {
                if (html.equals(shown)) return;
                try (OutputStream out = new FileOutputStream(cache())) {
                    out.write(html.getBytes(StandardCharsets.UTF_8));
                } catch (IOException ignored) {
                }
                show(html);
                Toast.makeText(this, "Zaktualizowano plan", Toast.LENGTH_SHORT).show();
            });
        } catch (IOException ignored) {
            // Offline: keep the page already shown.
        } finally {
            checking = false;
        }
    }

    private static String read(InputStream in) throws IOException {
        try (InputStream s = in) {
            return new String(s.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
