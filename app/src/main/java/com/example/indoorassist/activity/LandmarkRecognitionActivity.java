package com.example.indoorassist.activity;

import android.Manifest;
import android.content.pm.PackageManager;
import android.media.Image;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.os.Environment;
import android.speech.tts.TextToSpeech;
import android.view.Display;
import android.view.Surface;
import android.widget.CheckBox;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.indoorassist.R;
import com.example.indoorassist.ar.ARCameraPreviewRenderer;
import com.example.indoorassist.speech.TtsManager;
import com.example.indoorassist.vision.CapturedCameraImage;
import com.example.indoorassist.vision.LandmarkImageSample;
import com.example.indoorassist.vision.LandmarkObject;
import com.example.indoorassist.vision.LandmarkRepository;
import com.example.indoorassist.vision.OpenCvLandmarkEngine;
import com.example.indoorassist.vision.OrbFeatureSet;
import com.example.indoorassist.vision.RecognitionResult;
import com.example.indoorassist.vision.RecognitionStabilizer;
import com.google.ar.core.ArCoreApk;
import com.google.ar.core.Camera;
import com.google.ar.core.Config;
import com.google.ar.core.Frame;
import com.google.ar.core.Session;
import com.google.ar.core.TrackingState;
import com.google.ar.core.exceptions.CameraNotAvailableException;

import org.json.JSONObject;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Conservative offline recognition screen: an accepted object remains only an image candidate. */
public class LandmarkRecognitionActivity extends AppCompatActivity implements ARCameraPreviewRenderer.FrameCallback {
    private static final int CAMERA_REQUEST=2011; private static final long FRAME_INTERVAL_MS=700L;
    private GLSurfaceView surface; private TextView resultText,statusText,qualityText,debugText; private CheckBox ttsCheck, enhancementCheck;
    private Session session; private ARCameraPreviewRenderer renderer; private boolean installRequested,ttsReady; private volatile boolean enhancementEnabled = true; private long lastFrame;
    private final AtomicBoolean processing=new AtomicBoolean(); private final ExecutorService executor=Executors.newSingleThreadExecutor();
    private LandmarkRepository repository; private final OpenCvLandmarkEngine engine=new OpenCvLandmarkEngine(); private final RecognitionStabilizer stabilizer=new RecognitionStabilizer(3); private final TtsManager tts=TtsManager.getInstance();

    @Override protected void onCreate(Bundle state){super.onCreate(state);setContentView(R.layout.activity_landmark_recognition);repository=new LandmarkRepository(new File(getExternalFilesDir(Environment.DIRECTORY_PICTURES),"visual_landmarks"));surface=findViewById(R.id.landmark_recognition_surface);resultText=findViewById(R.id.text_landmark_recognition_result);statusText=findViewById(R.id.text_landmark_recognition_status);qualityText=findViewById(R.id.text_landmark_recognition_quality);debugText=findViewById(R.id.text_landmark_recognition_debug);ttsCheck=findViewById(R.id.check_landmark_tts);enhancementCheck=findViewById(R.id.check_landmark_enhancement);ttsCheck.setChecked(true);enhancementCheck.setOnCheckedChangeListener((button,checked)->enhancementEnabled=checked);resultText.setText(R.string.landmark_recognition_unknown);findViewById(R.id.button_landmark_recognition_back).setOnClickListener(v->finish());renderer=new ARCameraPreviewRenderer(this);surface.setEGLContextClientVersion(2);surface.setPreserveEGLContextOnPause(true);surface.setRenderer(renderer);surface.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);surface.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->updateGeometry());tts.acquire(this,s->ttsReady=s==TextToSpeech.SUCCESS);}
    @Override protected void onResume(){super.onResume();if(!cameraPermission()||!startSession())return;try{session.resume();renderer.setSession(session);updateGeometry();surface.onResume();}catch(CameraNotAvailableException e){showError(e);}}
    @Override protected void onPause(){surface.onPause();if(session!=null)session.pause();super.onPause();}
    @Override protected void onDestroy(){renderer.setSession(null);if(session!=null)session.close();executor.shutdown();tts.release(this);super.onDestroy();}
    private boolean cameraPermission(){if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)return true;ActivityCompat.requestPermissions(this,new String[]{Manifest.permission.CAMERA},CAMERA_REQUEST);return false;}
    private boolean startSession(){if(session!=null)return true;try{if(ArCoreApk.getInstance().requestInstall(this,!installRequested)==ArCoreApk.InstallStatus.INSTALL_REQUESTED){installRequested=true;statusText.setText(R.string.arcore_install_requested);return false;}if(!engine.initialize()){statusText.setText(R.string.landmark_recognition_not_ready);return false;}session=new Session(this);Config c=new Config(session);c.setFocusMode(Config.FocusMode.AUTO);session.configure(c);return true;}catch(Exception e){showError(e);return false;}}
    @Override public void onFrame(Frame frame){Camera camera=frame.getCamera();if(System.currentTimeMillis()-lastFrame<FRAME_INTERVAL_MS||!processing.compareAndSet(false,true))return;lastFrame=System.currentTimeMillis();String tracking=camera.getTrackingState().name();final boolean useEnhancement=enhancementEnabled;try(Image image=frame.acquireCameraImage()){CapturedCameraImage captured=CapturedCameraImage.from(image);executor.execute(()->recognize(captured,tracking,useEnhancement));}catch(Exception e){processing.set(false);runOnUiThread(()->showDebug(tracking,Float.NaN,Float.NaN,0,0,0,"CAMERA_IMAGE_UNAVAILABLE"));}}
    private void recognize(CapturedCameraImage captured,String tracking,boolean useEnhancement){try{engine.setContrastEnhancementEnabled(useEnhancement);OrbFeatureSet query=engine.extract(captured.getJpegBytes());List<LandmarkObject> objects=repository.loadObjects();RecognitionResult best=RecognitionResult.unknown("沒有可用的辨識參考影像");for(LandmarkObject object:objects)for(LandmarkImageSample sample:object.getSamples())if(sample.isValidForRecognition()){RecognitionResult candidate=engine.compare(query,OrbFeatureSet.fromBytes(repository.readDescriptor(object,sample)),object);if(candidate.getRansacInliers()>best.getRansacInliers())best=candidate;}boolean stable=stabilizer.accept(best);RecognitionResult finalResult=best;runOnUiThread(()->{showResult(finalResult,stable);showDebug(tracking,captured.getAverageLuma(),captured.getSharpness(),query.getRows(),finalResult.getRawGoodMatches(),finalResult.getRansacInliers(),finalResult.getStatus());});if(stabilizer.shouldAnnounce(best)&&ttsCheck.isChecked()&&ttsReady)tts.speak(getString(R.string.landmark_tts_found,best.getObjectName()),TextToSpeech.QUEUE_FLUSH,"landmark_"+best.getObjectId());repository.appendRecognitionLog(new JSONObject().put("timestamp",System.currentTimeMillis()).put("object_id",best.getObjectId()).put("object_name",best.getObjectName()).put("raw_good_matches",best.getRawGoodMatches()).put("ransac_inliers",best.getRansacInliers()).put("query_keypoints",query.getRows()).put("tracking_state",tracking).put("brightness",captured.getAverageLuma()).put("blur_score",captured.getSharpness()).put("clahe_enabled",useEnhancement).put("accepted",best.isAccepted()));}catch(Exception e){runOnUiThread(()->{statusText.setText(getString(R.string.landmark_recognition_status,e.getClass().getSimpleName()));showDebug(tracking,Float.NaN,Float.NaN,0,0,0,"FEATURE_INSUFFICIENT");});}finally{processing.set(false);}}
    private void showResult(RecognitionResult r,boolean stable){resultText.setText(stable&&r.isAccepted()?r.getObjectName():getString(R.string.landmark_recognition_unknown));statusText.setText(getString(R.string.landmark_recognition_status,r.getStatus()));qualityText.setText(getString(R.string.landmark_recognition_quality,r.getRawGoodMatches(),r.getRansacInliers()));}
    private void showDebug(String tracking,float brightness,float blur,int keypoints,int good,int inliers,String status){debugText.setText(getString(R.string.landmark_debug_recognition,tracking,brightness,blur,keypoints,good,inliers,status));}
    private void updateGeometry(){Display d=surface.getDisplay();renderer.setDisplayGeometry(d==null?Surface.ROTATION_0:d.getRotation(),surface.getWidth(),surface.getHeight());}
    private void showError(Exception e){runOnUiThread(()->statusText.setText(getString(R.string.arcore_unavailable,e.getClass().getSimpleName())));}
    @Override public void onRendererError(Exception e){showError(e);}
    @Override public void onRequestPermissionsResult(int request,String[] p,int[] results){super.onRequestPermissionsResult(request,p,results);if(request==CAMERA_REQUEST&&results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)onResume();else Toast.makeText(this,R.string.ar_camera_permission_denied,Toast.LENGTH_LONG).show();}
}
