//updated: 09_12_2026 - capture button: keeps last clear prediction + photo, opens scan result

package com.leaflens.app.ui.detect;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.activity.result.PickVisualMediaRequest;

import androidx.annotation.AttrRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.core.widget.ImageViewCompat;


import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.common.util.concurrent.ListenableFuture;
import com.leaflens.app.R;
import com.leaflens.app.detection.Classifiers;
import com.leaflens.app.detection.LeafClass;
import com.leaflens.app.detection.LeafClassifier;
import com.leaflens.app.detection.Prediction;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Full-screen camera page with REAL-TIME leaf analysis.
 * The live card shows: Scanning / Predicted / Cannot identify,
 * without the user having to capture a photo.
 * Capture is enabled only while a clear prediction is shown, and opens the result screen.
 */
public class DetectActivity extends AppCompatActivity {

    private static final String TAG = "DetectActivity";

    private static final long MIN_INTERVAL_MS = 1000;   // at most ~1 analysis per second
    private static final int MODEL_INPUT_SIZE = 224;    // MobileNetV2 input: 224 x 224
    private static final float CROP_FRACTION = 0.7f;    // analyse the centre 70% (scan frame area)
    private static final int PHOTO_MAX_SIZE = 720;      // saved photo size (px), keeps files small

    // Views
    private PreviewView previewView;
    private View topBar, bottomBar, btnCapture;
    private MaterialButton btnFlash;
    private MaterialCardView cardStatusIcon, cardStatusTag;
    private ImageView imgStatusIcon;
    private TextView tvStatusTitle, tvStatusSubtitle, tvStatusTag;

    // Camera
    private Camera camera;
    private boolean torchOn = false;

    // Detection
    private LeafClassifier classifier;   // set in onCreate (needs the app context for the phone model)
    private ExecutorService analysisExecutor;
    private long lastAnalysisTime = 0;

    // Stability (avoid flickering): a class must appear twice in a row to be shown
    private LeafClass pendingClass = null;
    private int lowConfidenceCount = 0;

    // Connection problems
    private int failureCount = 0;              // used on the analysis thread
    private boolean showingNoConnection = false; // used on the UI thread

    // What is shown on the card right now (used by Capture)
    private Prediction shownPrediction = null;
    private Bitmap shownPhoto = null;

    // Photo picker for the Gallery button (no storage permission needed)
    private final ActivityResultLauncher<PickVisualMediaRequest> pickPhoto =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) GalleryFlow.check(this, uri, this::launchPicker);
            });

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    startCamera();
                } else {
                    showPermissionDenied();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_detect);

        classifier = Classifiers.get(this);

        WindowInsetsControllerCompat bars =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        bars.setAppearanceLightStatusBars(false);
        bars.setAppearanceLightNavigationBars(false);

        bindViews();
        applyWindowInsets();

        findViewById(R.id.btnClose).setOnClickListener(v -> finish());
        findViewById(R.id.btnHelp).setOnClickListener(v -> showHelp());
        btnFlash.setOnClickListener(v -> toggleFlash());
        btnCapture.setOnClickListener(v -> openResult());

        findViewById(R.id.btnGallery).setOnClickListener(v ->
                com.leaflens.app.utils.IntroDialogs.showGalleryIntro(this, this::launchPicker));

        analysisExecutor = Executors.newSingleThreadExecutor();
        showScanning();

        if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            Toast.makeText(this, R.string.error_no_camera, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        if (hasCameraPermission()) {
            startCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (camera == null && hasCameraPermission()) {
            startCamera();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (analysisExecutor != null) {
            analysisExecutor.shutdown();
        }
    }

    private void bindViews() {
        previewView = findViewById(R.id.previewView);
        topBar = findViewById(R.id.topBar);
        bottomBar = findViewById(R.id.bottomBar);
        btnFlash = findViewById(R.id.btnFlash);
        btnCapture = findViewById(R.id.btnCapture);   // change if your capture button id is different
        cardStatusIcon = findViewById(R.id.cardStatusIcon);
        cardStatusTag = findViewById(R.id.cardStatusTag);
        imgStatusIcon = findViewById(R.id.imgStatusIcon);
        tvStatusTitle = findViewById(R.id.tvStatusTitle);
        tvStatusSubtitle = findViewById(R.id.tvStatusSubtitle);
        tvStatusTag = findViewById(R.id.tvStatusTag);
    }

    // ---------------------------------------------------------------
    // Camera
    // ---------------------------------------------------------------

    private boolean hasCameraPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Starts the back camera with two use cases: live Preview + live ImageAnalysis. */
    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> providerFuture =
                ProcessCameraProvider.getInstance(this);

        providerFuture.addListener(() -> {
            try {
                ProcessCameraProvider provider = providerFuture.get();

                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                        .build();
                analysis.setAnalyzer(analysisExecutor, this::analyzeFrame);

                provider.unbindAll();
                camera = provider.bindToLifecycle(
                        this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis);

                if (!camera.getCameraInfo().hasFlashUnit()) {
                    btnFlash.setEnabled(false);
                }

            } catch (Exception e) {
                Toast.makeText(this, R.string.error_camera_failed, Toast.LENGTH_LONG).show();
                finish();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void toggleFlash() {
        if (camera == null) return;
        torchOn = !torchOn;
        camera.getCameraControl().enableTorch(torchOn);

        int bg = torchOn
                ? ContextCompat.getColor(this, R.color.leaf_primary_dark)
                : 0x33FFFFFF;
        btnFlash.setBackgroundTintList(ColorStateList.valueOf(bg));
    }

    // ---------------------------------------------------------------
    // Real-time analysis (runs on the background analysis thread)
    // ---------------------------------------------------------------

    /** Called by CameraX for camera frames. Analyses one frame at a time. */
    private void analyzeFrame(@NonNull ImageProxy image) {
        try {
            long now = System.currentTimeMillis();
            if (now - lastAnalysisTime < MIN_INTERVAL_MS) {
                return; // too soon: skip this frame
            }
            lastAnalysisTime = now;

            // Turn the frame upright (same orientation the model was trained on)
            Bitmap frame = rotate(image.toBitmap(), image.getImageInfo().getRotationDegrees());
            Bitmap square = cropCentre(frame);   // scan frame area (also the saved photo)
            Bitmap input = Bitmap.createScaledBitmap(square, MODEL_INPUT_SIZE, MODEL_INPUT_SIZE, true);

            Prediction prediction = classifier.classify(input);
            failureCount = 0;

            Bitmap photo = shrink(square);
            runOnUiThread(() -> handlePrediction(prediction, photo));

        } catch (Exception e) {
            Log.w(TAG, "Frame analysis failed", e);
            failureCount++;
            if (failureCount >= 2) {
                runOnUiThread(this::showNoConnection);
            }
        } finally {
            image.close(); // always release the frame so CameraX can send the next one
        }
    }

    /** Rotates the camera frame so the leaf is upright. */
    private Bitmap rotate(Bitmap bitmap, int degrees) {
        if (degrees == 0) return bitmap;
        Matrix matrix = new Matrix();
        matrix.postRotate(degrees);
        return Bitmap.createBitmap(bitmap, 0, 0,
                bitmap.getWidth(), bitmap.getHeight(), matrix, true);
    }

    /** Crops the centre square (scan frame area). */
    private Bitmap cropCentre(Bitmap frame) {
        int size = Math.round(Math.min(frame.getWidth(), frame.getHeight()) * CROP_FRACTION);
        int x = (frame.getWidth() - size) / 2;
        int y = (frame.getHeight() - size) / 2;
        return Bitmap.createBitmap(frame, x, y, size, size);
    }

    /** Makes the saved photo at most PHOTO_MAX_SIZE px (smaller file, still clear). */
    private Bitmap shrink(Bitmap square) {
        if (square.getWidth() <= PHOTO_MAX_SIZE) return square;
        return Bitmap.createScaledBitmap(square, PHOTO_MAX_SIZE, PHOTO_MAX_SIZE, true);
    }

    // ---------------------------------------------------------------
    // Live result card (runs on the UI thread)
    // ---------------------------------------------------------------

    /** Decides what to show, with simple smoothing so the card doesn't flicker. */
    private void handlePrediction(Prediction p, Bitmap photo) {
        if (isFinishing() || isDestroyed()) return;

        // Connection is back -> clear the "No connection" message
        if (showingNoConnection) {
            showingNoConnection = false;
            showScanning();
        }

        if (p.isIdentified()) {
            lowConfidenceCount = 0;
            if (p.leafClass == pendingClass) {
                showPredicted(p, photo);     // same class twice in a row -> show it
            } else {
                pendingClass = p.leafClass;  // new class -> wait for one confirmation
            }
        } else {
            pendingClass = null;
            lowConfidenceCount++;
            if (lowConfidenceCount >= 2) {
                showCannotIdentify();        // uncertain twice in a row
            }
        }
    }

    private void showScanning() {
        setStatusIcon(R.drawable.ic_nav_detect,
                com.google.android.material.R.attr.colorSurfaceVariant,
                com.google.android.material.R.attr.colorOnSurfaceVariant);
        tvStatusTitle.setText(R.string.status_scanning);
        tvStatusSubtitle.setText(R.string.status_scanning_hint);
        cardStatusTag.setVisibility(View.GONE);
        clearCapture();
    }

    private void showPredicted(Prediction p, Bitmap photo) {
        if (p.leafClass == null) return;   // safety: nothing to show
        boolean disease = p.leafClass.isDisease;
        int bgAttr = disease
                ? com.google.android.material.R.attr.colorTertiaryContainer
                : com.google.android.material.R.attr.colorPrimaryContainer;
        int fgAttr = disease
                ? com.google.android.material.R.attr.colorOnTertiaryContainer
                : com.google.android.material.R.attr.colorOnPrimaryContainer;

        setStatusIcon(R.drawable.ic_chilli, bgAttr, fgAttr);

        // "Leaf curl virus · 91%"
        tvStatusTitle.setText(getString(R.string.format_prediction,
                getString(p.leafClass.nameRes), p.confidencePercent()));

        // "Predicted · Sample result"
        String subtitle = getString(R.string.status_predicted);
        if (p.isSample) {
            subtitle += " · " + getString(R.string.label_sample_result);
        }
        tvStatusSubtitle.setText(subtitle);

        // "Disease" (chilli red) or "Healthy" (green) tag
        cardStatusTag.setCardBackgroundColor(themeColor(bgAttr));
        tvStatusTag.setTextColor(themeColor(fgAttr));
        tvStatusTag.setText(disease ? R.string.tag_disease : R.string.tag_healthy);
        cardStatusTag.setVisibility(View.VISIBLE);

        // remember for Capture
        shownPrediction = p;
        shownPhoto = photo;
        setCaptureEnabled(true);
    }

    private void showCannotIdentify() {
        setStatusIcon(R.drawable.ic_help,
                com.google.android.material.R.attr.colorSecondaryContainer,
                com.google.android.material.R.attr.colorOnSecondaryContainer);
        tvStatusTitle.setText(R.string.status_cannot_identify);
        tvStatusSubtitle.setText(R.string.status_cannot_identify_hint);
        cardStatusTag.setVisibility(View.GONE);
        clearCapture();   // unclear results cannot be saved
    }

    private void showNoConnection() {
        if (isFinishing() || isDestroyed()) return;
        showingNoConnection = true;
        pendingClass = null;

        setStatusIcon(R.drawable.ic_wifi_off,
                com.google.android.material.R.attr.colorErrorContainer,
                com.google.android.material.R.attr.colorOnErrorContainer);
        tvStatusTitle.setText(R.string.status_no_connection);
        tvStatusSubtitle.setText(R.string.status_no_connection_hint);
        cardStatusTag.setVisibility(View.GONE);
        clearCapture();
    }

    private void setStatusIcon(@DrawableRes int iconRes, @AttrRes int bgAttr, @AttrRes int fgAttr) {
        cardStatusIcon.setCardBackgroundColor(themeColor(bgAttr));
        imgStatusIcon.setImageResource(iconRes);
        ImageViewCompat.setImageTintList(imgStatusIcon, ColorStateList.valueOf(themeColor(fgAttr)));
    }

    private int themeColor(@AttrRes int attr) {
        return MaterialColors.getColor(cardStatusIcon, attr);
    }

    // ---------------------------------------------------------------
    // Capture -> scan result
    // ---------------------------------------------------------------

    private void clearCapture() {
        shownPrediction = null;
        shownPhoto = null;
        setCaptureEnabled(false);
    }

    /** Capture works only while a clear prediction is on the card (dimmed otherwise). */
    private void setCaptureEnabled(boolean enabled) {
        btnCapture.setEnabled(enabled);
        btnCapture.setAlpha(enabled ? 1f : 0.4f);
    }

    /** Opens the photo picker (images only). */
    private void launchPicker() {
        pickPhoto.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build());
    }

    /** Saves the shown photo to a temporary file and opens the result screen. */
    private void openResult() {
        if (shownPrediction == null || shownPhoto == null) return;

        File photoFile = new File(getCacheDir(), "capture.jpg");
        try (FileOutputStream out = new FileOutputStream(photoFile)) {
            shownPhoto.compress(Bitmap.CompressFormat.JPEG, 90, out);
        } catch (Exception e) {
            Log.w(TAG, "Could not save captured photo", e);
            Toast.makeText(this, R.string.error_generic, Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(this, ScanResultActivity.class);
        intent.putExtra(ScanResultActivity.EXTRA_CLASS_KEY, shownPrediction.leafClass.name());
        intent.putExtra(ScanResultActivity.EXTRA_CONFIDENCE, shownPrediction.confidencePercent() / 100f);
        intent.putExtra(ScanResultActivity.EXTRA_IMAGE_PATH, photoFile.getAbsolutePath());
        startActivity(intent);
    }

    // ---------------------------------------------------------------
    // Dialogs and layout helpers
    // ---------------------------------------------------------------

    private void showPermissionDenied() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_permission_title)
                .setMessage(R.string.dialog_permission_message)
                .setCancelable(false)
                .setNegativeButton(R.string.btn_cancel, (d, w) -> finish())
                .setPositiveButton(R.string.btn_open_settings, (d, w) -> openAppSettings())
                .show();
    }

    private void openAppSettings() {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", getPackageName(), null));
        startActivity(intent);
    }

    private void showHelp() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.help_title)
                .setMessage(R.string.help_message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void applyWindowInsets() {
        int topPad = topBar.getPaddingTop();
        int bottomPad = bottomBar.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            topBar.setPadding(topBar.getPaddingLeft(), topPad + sys.top,
                    topBar.getPaddingRight(), topBar.getPaddingBottom());
            bottomBar.setPadding(bottomBar.getPaddingLeft(), bottomBar.getPaddingTop(),
                    bottomBar.getPaddingRight(), bottomPad + sys.bottom);
            return insets;
        });
    }
}