package com.example.indoorassist.activity;

import android.Manifest;
import android.content.pm.PackageManager;
import android.media.Image;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.os.Environment;
import android.view.Display;
import android.view.Surface;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.indoorassist.R;
import com.example.indoorassist.ar.ARCameraPreviewRenderer;
import com.example.indoorassist.vision.CapturedCameraImage;
import com.example.indoorassist.vision.LandmarkImageSample;
import com.example.indoorassist.vision.LandmarkObject;
import com.example.indoorassist.vision.LandmarkRepository;
import com.example.indoorassist.vision.OpenCvLandmarkEngine;
import com.example.indoorassist.vision.OrbFeatureSet;
import com.google.ar.core.ArCoreApk;
import com.google.ar.core.Camera;
import com.google.ar.core.Config;
import com.google.ar.core.Frame;
import com.google.ar.core.Session;
import com.google.ar.core.TrackingState;
import com.google.ar.core.exceptions.CameraNotAvailableException;

import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Captures ARCore CPU images for offline landmark teaching; no pose or map transform is used. */
public class LandmarkTeachingActivity extends AppCompatActivity implements ARCameraPreviewRenderer.FrameCallback {
    private static final int CAMERA_REQUEST = 2010;
    private GLSurfaceView surface; private TextView status, count, debug; private EditText name, mapX, mapY, mapHeading, nodeId;
    private Spinner type; private CheckBox measured, enhancement;
    private Session session; private ARCameraPreviewRenderer renderer; private boolean installRequested, captureRequested, captureEnhancement;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private LandmarkRepository repository; private LandmarkObject object; private final OpenCvLandmarkEngine engine = new OpenCvLandmarkEngine();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setContentView(R.layout.activity_landmark_teaching);
        repository = new LandmarkRepository(new File(getExternalFilesDir(Environment.DIRECTORY_PICTURES), "visual_landmarks"));
        surface=findViewById(R.id.landmark_teaching_surface); status=findViewById(R.id.text_landmark_teaching_status); count=findViewById(R.id.text_landmark_count); debug=findViewById(R.id.text_landmark_capture_debug);
        name=findViewById(R.id.input_landmark_name); type=findViewById(R.id.spinner_landmark_type); mapX=findViewById(R.id.input_landmark_map_x); mapY=findViewById(R.id.input_landmark_map_y); mapHeading=findViewById(R.id.input_landmark_map_heading); nodeId=findViewById(R.id.input_landmark_node); measured=findViewById(R.id.check_landmark_fixed_verified); enhancement=findViewById(R.id.check_landmark_enhancement);
        ArrayList<String> types=new ArrayList<>(); types.add(LandmarkObject.MOVABLE_OBJECT); types.add(LandmarkObject.FIXED_LANDMARK); type.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, types));
        renderer=new ARCameraPreviewRenderer(this); surface.setEGLContextClientVersion(2); surface.setPreserveEGLContextOnPause(true); surface.setRenderer(renderer); surface.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY); surface.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->updateGeometry());
        findViewById(R.id.button_landmark_capture).setOnClickListener(v -> requestCapture());
        findViewById(R.id.button_landmark_save_draft).setOnClickListener(v -> saveDraft());
        findViewById(R.id.button_landmark_teaching_back).setOnClickListener(v->finish());
        loadExisting(getIntent().getStringExtra("object_id"));
    }
    private void loadExisting(String objectId) { if(objectId==null) { updateCount(); return; } executor.execute(()->{try{for(LandmarkObject item:repository.loadObjects())if(item.getObjectId().equals(objectId)){object=item;runOnUiThread(()->{name.setText(item.getObjectName());type.setSelection(item.isFixedLandmark()?1:0);updateCount();});break;}}catch(Exception ignored){}}); }
    @Override protected void onResume(){super.onResume(); if(!cameraPermission()||!startSession())return; try{session.resume();renderer.setSession(session);updateGeometry();surface.onResume();}catch(CameraNotAvailableException e){status.setText(getString(R.string.arcore_unavailable,e.getClass().getSimpleName()));}}
    @Override protected void onPause(){surface.onPause();if(session!=null)session.pause();super.onPause();}
    @Override protected void onDestroy(){renderer.setSession(null);if(session!=null)session.close();executor.shutdown();super.onDestroy();}
    private boolean cameraPermission(){if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)return true;ActivityCompat.requestPermissions(this,new String[]{Manifest.permission.CAMERA},CAMERA_REQUEST);return false;}
    private boolean startSession(){if(session!=null)return true;try{if(ArCoreApk.getInstance().requestInstall(this,!installRequested)==ArCoreApk.InstallStatus.INSTALL_REQUESTED){installRequested=true;status.setText(R.string.arcore_install_requested);return false;}session=new Session(this);Config c=new Config(session);c.setFocusMode(Config.FocusMode.AUTO);session.configure(c);if(!engine.initialize()){status.setText(R.string.landmark_recognition_not_ready);return false;}return true;}catch(Exception e){status.setText(getString(R.string.arcore_unavailable,e.getClass().getSimpleName()));return false;}}
    private void requestCapture(){if(object==null&&name.getText().toString().trim().isEmpty()){status.setText(R.string.landmark_name_required);return;}captureEnhancement=enhancement.isChecked();captureRequested=true;status.setText(R.string.landmark_capture_waiting);}
    private void saveDraft(){if(object!=null){status.setText(R.string.landmark_draft_saved);return;}if(name.getText().toString().trim().isEmpty()){status.setText(R.string.landmark_name_required);return;}executor.execute(()->{try{object=createObject();repository.saveObject(object);runOnUiThread(()->{status.setText(R.string.landmark_draft_saved);updateCount();});}catch(Exception e){showFailure("STORAGE_FAILED");}});}
    @Override public void onFrame(Frame frame){
        Camera camera=frame.getCamera(); if(!captureRequested)return; captureRequested=false;
        String tracking=camera.getTrackingState().name();
        try(Image image=frame.acquireCameraImage()){ save(CapturedCameraImage.from(image), tracking, captureEnhancement); }
        catch(Exception e){ showDebug(tracking, Float.NaN, Float.NaN, 0, "NOT_SAVED", "CAMERA_IMAGE_UNAVAILABLE"); status.setText(getString(R.string.landmark_capture_failed,"CAMERA_IMAGE_UNAVAILABLE")); }
    }
    private void save(CapturedCameraImage captured,String tracking,boolean useEnhancement){executor.execute(()->{int featureCount=0;OrbFeatureSet features=null;String reason=captured.getFailureReason();try{if(object==null)object=createObject();try{engine.setContrastEnhancementEnabled(useEnhancement);features=engine.extract(captured.getJpegBytes());featureCount=features.getRows();}catch(Exception ignored){reason="FEATURE_INSUFFICIENT";}if(featureCount<8&&"NONE".equals(reason))reason="FEATURE_INSUFFICIENT";if(!TrackingState.TRACKING.name().equals(tracking)&&"NONE".equals(reason))reason="TRACKING_UNAVAILABLE";boolean recognitionValid=captured.isRecognitionQualityUsable()&&featureCount>=8;boolean localizationValid=recognitionValid&&TrackingState.TRACKING.name().equals(tracking)&&object.isEligibleForMapCandidate();String id=UUID.randomUUID().toString();String descriptorPath=recognitionValid?"features/"+id+".orb":"";LandmarkImageSample sample=new LandmarkImageSample(id,"images/"+id+".jpg",descriptorPath,System.currentTimeMillis(),captured.getWidth(),captured.getHeight(),displayRotation(),featureCount,captured.getQuality(),tracking,captured.getAverageLuma(),captured.getSharpness(),reason,recognitionValid,localizationValid);repository.saveTeachingSample(object,sample,captured.getJpegBytes(),recognitionValid?features.toBytes():null);repository.appendDebugLog(new JSONObject().put("timestamp",System.currentTimeMillis()).put("kind","teaching_capture").put("tracking_state",tracking).put("brightness",captured.getAverageLuma()).put("blur_score",captured.getSharpness()).put("orb_keypoints",featureCount).put("save_status","SAVED").put("failure_reason",reason).put("valid_for_recognition",recognitionValid).put("valid_for_localization",localizationValid).put("clahe_enabled",useEnhancement));final int savedFeatures=featureCount;final String savedReason=reason;final boolean finalRecognitionValid=recognitionValid;runOnUiThread(()->{showDebug(tracking,captured.getAverageLuma(),captured.getSharpness(),savedFeatures,"SAVED",savedReason);if(finalRecognitionValid)status.setText(R.string.landmark_capture_saved);else status.setText(getString(R.string.landmark_capture_saved_diagnostic,savedReason));updateCount();});}catch(Exception e){showFailure("STORAGE_FAILED");}});}
    private void showFailure(String reason){runOnUiThread(()->{status.setText(getString(R.string.landmark_capture_failed,reason));showDebug("UNKNOWN",Float.NaN,Float.NaN,0,"NOT_SAVED",reason);});}
    private void showDebug(String tracking,float brightness,float blur,int features,String saved,String reason){debug.setText(getString(R.string.landmark_debug_capture,tracking,brightness,blur,features,saved,reason));}
    private LandmarkObject createObject(){String selected=(String)type.getSelectedItem();long now=System.currentTimeMillis();LandmarkObject.FixedLandmarkMetadata fixed=null;if(LandmarkObject.FIXED_LANDMARK.equals(selected)){double x=parse(mapX),y=parse(mapY),h=parse(mapHeading);boolean verified=measured.isChecked()&&Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(h);fixed=new LandmarkObject.FixedLandmarkMetadata("nb2f","NB2F",UUID.randomUUID().toString(),x,y,h,verified?"VERIFIED":"UNVERIFIED",nodeId.getText().toString().trim(),"NOT_CALIBRATED");}return new LandmarkObject(UUID.randomUUID().toString(),name.getText().toString().trim(),selected,now,now,new ArrayList<>(),fixed,null);}
    private double parse(EditText input){try{return Double.parseDouble(input.getText().toString().trim());}catch(Exception e){return Double.NaN;}}
    private void updateCount(){count.setText(getString(R.string.landmark_count,object==null?0:object.getSamples().size()));}
    private void updateGeometry(){Display d=surface.getDisplay();renderer.setDisplayGeometry(d==null?Surface.ROTATION_0:d.getRotation(),surface.getWidth(),surface.getHeight());}
    private int displayRotation(){Display d=surface.getDisplay();int r=d==null?0:d.getRotation();return r==Surface.ROTATION_90?90:r==Surface.ROTATION_180?180:r==Surface.ROTATION_270?270:0;}
    @Override public void onRendererError(Exception e){runOnUiThread(()->status.setText(getString(R.string.arcore_unavailable,e.getClass().getSimpleName())));}
    @Override public void onRequestPermissionsResult(int request,String[] p,int[] results){super.onRequestPermissionsResult(request,p,results);if(request==CAMERA_REQUEST&&results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)onResume();else Toast.makeText(this,R.string.ar_camera_permission_denied,Toast.LENGTH_LONG).show();}
}
