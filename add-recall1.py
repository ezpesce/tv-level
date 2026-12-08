import pathlib

# Manifest: the accessibility service.
p = pathlib.Path("app/src/main/AndroidManifest.xml")
t = p.read_text(encoding="utf-8")
t = t.replace("""    </application>""",
"""        <service
            android:name=".RecallAccessibilityService"
            android:exported="true"
            android:label="@string/accessibility_label"
            android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE">
            <intent-filter>
                <action android:name="android.accessibilityservice.AccessibilityService" />
            </intent-filter>
            <meta-data
                android:name="android.accessibilityservice"
                android:resource="@xml/accessibility_service_config" />
        </service>
    </application>""")
p.write_text(t, encoding="utf-8")

# LevelerService: single instance, toggle from the remote, no auto panel.
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/LevelerService.java")
t = p.read_text(encoding="utf-8")
t = t.replace("""    private DynamicsProcessing processor;""",
"""    private static volatile LevelerService instance;
    private final android.os.Handler mainHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private DynamicsProcessing processor;""")
t = t.replace("""    @Override
    public void onCreate() {
        super.onCreate();""",
"""    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;""")
t = t.replace("""    @Override
    public void onDestroy() {
        release();""",
"""    @Override
    public void onDestroy() {
        if (instance == this) {
            instance = null;
        }
        hideFloating();
        release();""")
t = t.replace("""    private void activate(String profileId) {""",
"""    /** Called by the accessibility service when the learned button is pressed. */
    static void togglePanelFromAccessibility() {
        LevelerService s = instance;
        if (s != null) {
            s.mainHandler.post(s::toggleFloating);
        }
    }

    private void toggleFloating() {
        if (floating != null) {
            hideFloating();
        } else {
            showFloating();
        }
    }

    private void activate(String profileId) {""")
t = t.replace("""            updateNotification("Activo · " + Profiles.name(profileId));
            showFloating();""",
"""            updateNotification("Activo · " + Profiles.name(profileId));""")
t = t.replace("""        panel.setFocusable(true);
        panel.setFocusableInTouchMode(true);""",
"""        panel.setFocusable(true);
        panel.setFocusableInTouchMode(true);
        panel.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK
                    && event.getAction() == android.view.KeyEvent.ACTION_UP) {
                hideFloating();
                return true;
            }
            return false;
        });""")
p.write_text(t, encoding="utf-8")
print("service ok")
