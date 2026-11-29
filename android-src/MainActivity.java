package pe.zumaingenieros.agenda;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(ZumaCalendarPlugin.class);
        registerPlugin(ZumaBioPlugin.class);
        registerPlugin(ZumaOcrPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
