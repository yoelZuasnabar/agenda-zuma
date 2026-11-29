package pe.zumaingenieros.agenda;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.util.Base64;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * Agenda ZUMA: lee el texto de una foto o captura en el mismo teléfono (ML Kit, sin internet)
 * y recibe las imágenes o textos que se comparten a la app desde WhatsApp, la Galería u otras apps.
 */
@CapacitorPlugin(name = "ZumaOcr")
public class ZumaOcrPlugin extends Plugin {

    private static final int MAX_BYTES = 25 * 1024 * 1024;
    private static final int MAX_PLANO = 3 * 1024 * 1024;
    private static final int LADO = 2400;

    private String pendingData = null;
    private String pendingMime = null;
    private String pendingText = null;

    @PluginMethod
    public void recognize(PluginCall call) {
        String data = call.getString("data");
        if (data == null || data.isEmpty()) {
            call.reject("Sin imagen");
            return;
        }
        int coma = data.indexOf(',');
        if (data.startsWith("data:") && coma > 0) data = data.substring(coma + 1);
        final Bitmap bmp;
        try {
            byte[] bytes = Base64.decode(data, Base64.DEFAULT);
            bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (Exception e) {
            call.reject("No se pudo abrir la imagen");
            return;
        }
        if (bmp == null) {
            call.reject("No se pudo abrir la imagen");
            return;
        }
        final TextRecognizer rec = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        rec.process(InputImage.fromBitmap(bmp, 0))
            .addOnSuccessListener(t -> {
                JSArray lines = new JSArray();
                int bi = 0;
                for (Text.TextBlock b : t.getTextBlocks()) {
                    for (Text.Line l : b.getLines()) {
                        JSObject o = new JSObject();
                        o.put("t", l.getText());
                        o.put("b", bi);
                        Rect r = l.getBoundingBox();
                        if (r != null) {
                            o.put("x", r.left);
                            o.put("y", r.top);
                            o.put("w", r.width());
                            o.put("h", r.height());
                        }
                        lines.put(o);
                    }
                    bi++;
                }
                JSObject res = new JSObject();
                res.put("text", t.getText());
                res.put("lines", lines);
                res.put("w", bmp.getWidth());
                res.put("h", bmp.getHeight());
                call.resolve(res);
                rec.close();
            })
            .addOnFailureListener(e -> {
                call.reject("No se pudo leer el texto: " + e.getMessage());
                rec.close();
            });
    }

    /** Entrega (una sola vez) la imagen o el texto que llegó con «Compartir». */
    @PluginMethod
    public void shared(PluginCall call) {
        JSObject o = new JSObject();
        if (pendingData != null) {
            o.put("data", pendingData);
            o.put("mime", pendingMime);
        }
        if (pendingText != null) o.put("text", pendingText);
        pendingData = null;
        pendingMime = null;
        pendingText = null;
        call.resolve(o);
    }

    @Override
    protected void handleOnNewIntent(Intent intent) {
        super.handleOnNewIntent(intent);
        if (intent == null || !Intent.ACTION_SEND.equals(intent.getAction())) return;
        String type = intent.getType();
        boolean got = false;
        try {
            if (type != null && type.startsWith("image/")) {
                Uri uri = stream(intent);
                byte[] bytes = uri != null ? readAll(uri) : null;
                if (bytes != null) {
                    String mime = type;
                    if (bytes.length > MAX_PLANO) {
                        byte[] small = shrink(bytes);
                        if (small != null) {
                            bytes = small;
                            mime = "image/jpeg";
                        }
                    }
                    pendingData = Base64.encodeToString(bytes, Base64.NO_WRAP);
                    pendingMime = mime;
                    got = true;
                }
            } else {
                CharSequence txt = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
                if (txt != null && txt.length() > 0) {
                    pendingText = txt.toString();
                    got = true;
                }
            }
        } catch (Exception e) {
            got = false;
        }
        Activity act = getActivity();
        if (act != null && intent == act.getIntent()) act.setIntent(new Intent(Intent.ACTION_MAIN));
        if (got) notifyListeners("shared", new JSObject(), true);
    }

    @SuppressWarnings("deprecation")
    private Uri stream(Intent intent) {
        Uri u;
        if (Build.VERSION.SDK_INT >= 33) u = intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class);
        else u = (Uri) intent.getParcelableExtra(Intent.EXTRA_STREAM);
        if (u == null) {
            ClipData cd = intent.getClipData();
            if (cd != null && cd.getItemCount() > 0) u = cd.getItemAt(0).getUri();
        }
        return u;
    }

    private byte[] readAll(Uri uri) throws Exception {
        try (InputStream in = getContext().getContentResolver().openInputStream(uri)) {
            if (in == null) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            int tot = 0;
            while ((n = in.read(buf)) > 0) {
                tot += n;
                if (tot > MAX_BYTES) return null;
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        }
    }

    /** Reduce fotos grandes respetando la orientación de la cámara. */
    private byte[] shrink(byte[] bytes) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
            int s = 1;
            while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= LADO) s *= 2;
            BitmapFactory.Options d = new BitmapFactory.Options();
            d.inSampleSize = s;
            Bitmap b = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, d);
            if (b == null) return null;
            int rot = 0;
            try {
                int ori = new ExifInterface(new ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                if (ori == ExifInterface.ORIENTATION_ROTATE_90) rot = 90;
                else if (ori == ExifInterface.ORIENTATION_ROTATE_180) rot = 180;
                else if (ori == ExifInterface.ORIENTATION_ROTATE_270) rot = 270;
            } catch (Exception e) {
                rot = 0;
            }
            if (rot != 0) {
                Matrix m = new Matrix();
                m.postRotate(rot);
                b = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.JPEG, 88, out);
            return out.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }
}
