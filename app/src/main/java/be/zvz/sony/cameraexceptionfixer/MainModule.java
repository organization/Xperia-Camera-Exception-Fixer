package be.zvz.sony.cameraexceptionfixer;

import android.annotation.SuppressLint;

import androidx.annotation.NonNull;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.annotations.BeforeInvocation;
import io.github.libxposed.api.annotations.XposedHooker;

@SuppressLint({"PrivateApi", "BlockedPrivateApi"})
public class MainModule extends XposedModule {
    private static final String CLASS_MIGRATOR = "jp.co.sony.mc.camera.setting.CameraProSettingMigrator";
    private static final String CLASS_SETTINGS = "jp.co.sony.mc.camera.setting.CameraSettings";
    private static final String CLASS_PREFERENCES = "jp.co.sony.mc.camera.setting.CameraProPreferences";
    private static final String CLASS_HOLDER = "jp.co.sony.mc.camera.configuration.parameters.UserSettingValueHolder";
    private static final String CLASS_FLASH = "jp.co.sony.mc.camera.configuration.parameters.Flash";
    private static final String CLASS_RESOLUTION = "jp.co.sony.mc.camera.configuration.parameters.Resolution";
    private static final String CLASS_DISTORTION = "jp.co.sony.mc.camera.configuration.parameters.DistortionCorrection";
    private static final String CLASS_CAPTURING_MODE = "jp.co.sony.mc.camera.configuration.parameters.CapturingMode";
    private static final String CLASS_CAMERA_ID = "jp.co.sony.mc.camera.device.CameraInfo$CameraId";
    private static XposedModule module;

    public MainModule(XposedInterface base, ModuleLoadedParam param) {
        super(base, param);
        module = this;
        this.log("Init module");
    }

    @Override
    public void onPackageLoaded(@NonNull PackageLoadedParam param) {
        super.onPackageLoaded(param);

        try {
            ClassLoader cl = param.getClassLoader();

            Class<?> migratorClass = cl.loadClass(CLASS_MIGRATOR);
            Class<?> capturingModeClass = cl.loadClass(CLASS_CAPTURING_MODE);
            Class<?> cameraIdClass = cl.loadClass(CLASS_CAMERA_ID);
            Class<?> prefsClass = cl.loadClass(CLASS_PREFERENCES);

            Method targetMethod = migratorClass.getDeclaredMethod(
                    "removeInvalidSettings",
                    capturingModeClass, cameraIdClass, prefsClass
            );
            targetMethod.setAccessible(true);

            hook(targetMethod, MigratorHooker.class);
            this.log("Hook registered for removeInvalidSettings");

        } catch (Throwable t) {
            this.log("Failed to register hook", t);
        }
    }

    @XposedHooker
    private static class MigratorHooker implements Hooker {
        private static volatile boolean isInitialized = false;

        // Key Objects
        private static Object KEY_FLASH;
        private static Object KEY_RESOLUTION;
        private static Object KEY_DISTORTION;
        private static Object KEY_ASPECT_RATIO;
        private static Object NO_VALUE;

        // Enum
        private static String FLASH_LED_ON_NAME;

        // MethodHandles
        /**
         * prefs.get(Key, Default)
         */
        private static MethodHandle mhPrefsGet;
        /**
         * prefs.remove(Key)
         */
        private static MethodHandle mhPrefsRemove;
        /**
         * prefs.commit()
         */
        private static MethodHandle mhPrefsCommit;

        /**
         * Resolution.valueOf(Class, String)
         */
        private static MethodHandle mhResolutionValueOf;
        /**
         * Resolution.isSupportedValue(CapturingMode, CameraId, Resolution)
         */
        private static MethodHandle mhResolutionIsSupported;
        /**
         * DistortionCorrection.valueOf(Class, String)
         */
        private static MethodHandle mhDistortionValueOf;

        private static Class<?> classResolution;
        private static Class<?> classDistortion;

        @BeforeInvocation
        public static void before(@NonNull BeforeHookCallback callback) {
            try {
                Object capturingMode = callback.getArgs()[0];
                Object cameraId = callback.getArgs()[1];
                Object prefs = callback.getArgs()[2];

                if (prefs == null) {
                    callback.returnAndSkip(null);
                    return;
                }

                if (!isInitialized) {
                    initializeHandles(prefs.getClass().getClassLoader());
                    module.log("Handles initialized");
                }

                boolean isChanged = false;

                Object flashVal = mhPrefsGet.invoke(prefs, KEY_FLASH, NO_VALUE);
                if (flashVal != NO_VALUE && FLASH_LED_ON_NAME.equals(String.valueOf(flashVal))) {
                    mhPrefsRemove.invoke(prefs, KEY_FLASH);
                    isChanged = true;
                }

                Object resolutionVal = mhPrefsGet.invoke(prefs, KEY_RESOLUTION, NO_VALUE);
                if (resolutionVal != NO_VALUE) {
                    try {
                        String valStr = String.valueOf(resolutionVal);
                        // Resolution.valueOf(Resolution.class, valStr)
                        Object resEnum = mhResolutionValueOf.invoke(classResolution, valStr);
                        // Resolution.isSupportedValue(...)
                        boolean isSupported = (boolean) mhResolutionIsSupported.invoke(capturingMode, cameraId, resEnum);

                        if (!isSupported) {
                            mhPrefsRemove.invoke(prefs, KEY_RESOLUTION);
                            mhPrefsRemove.invoke(prefs, KEY_ASPECT_RATIO);
                            isChanged = true;
                        }
                    } catch (Throwable ignored) {
                        mhPrefsRemove.invoke(prefs, KEY_RESOLUTION);
                        mhPrefsRemove.invoke(prefs, KEY_ASPECT_RATIO);
                        isChanged = true;
                    }
                }

                Object distortionVal = mhPrefsGet.invoke(prefs, KEY_DISTORTION, NO_VALUE);
                if (distortionVal != NO_VALUE) {
                    try {
                        String valStr = String.valueOf(distortionVal);
                        // DistortionCorrection.valueOf(DistortionCorrection.class, valStr)
                        mhDistortionValueOf.invoke(classDistortion, valStr);
                    } catch (Throwable ignored) {
                        mhPrefsRemove.invoke(prefs, KEY_DISTORTION);
                        isChanged = true;
                    }
                }

                if (isChanged) {
                    mhPrefsCommit.invoke(prefs);
                }

                callback.returnAndSkip(null);

            } catch (Throwable t) {
                module.log("Error inside hook logic", t);
                callback.throwAndSkip(null);
            }
        }

        private static synchronized void initializeHandles(ClassLoader cl) throws Throwable {
            if (isInitialized) return;

            MethodHandles.Lookup lookup = MethodHandles.lookup();

            Class<?> classSettings = cl.loadClass(CLASS_SETTINGS);
            Class<?> classPrefs = cl.loadClass(CLASS_PREFERENCES);
            Class<?> classHolder = cl.loadClass(CLASS_HOLDER);
            Class<?> classFlash = cl.loadClass(CLASS_FLASH);
            classResolution = cl.loadClass(CLASS_RESOLUTION);
            classDistortion = cl.loadClass(CLASS_DISTORTION);
            Class<?> classCapturingMode = cl.loadClass(CLASS_CAPTURING_MODE);
            Class<?> classCameraId = cl.loadClass(CLASS_CAMERA_ID);

            KEY_FLASH = getStaticFieldValue(classSettings, "FLASH");
            KEY_RESOLUTION = getStaticFieldValue(classSettings, "RESOLUTION");
            KEY_DISTORTION = getStaticFieldValue(classSettings, "DISTORTION_CORRECTION");
            KEY_ASPECT_RATIO = getStaticFieldValue(classSettings, "ASPECT_RATIO");

            NO_VALUE = getStaticFieldValue(classHolder, "NO_VALUE");

            Object ledOnEnum = getStaticFieldValue(classFlash, "LED_ON");
            FLASH_LED_ON_NAME = ledOnEnum.toString(); // "LED_ON"

            Class<?> classKey = KEY_FLASH.getClass();

            mhPrefsGet = lookup.findVirtual(classPrefs, "get", MethodType.methodType(Object.class, classKey, classHolder));

            mhPrefsRemove = lookup.findVirtual(classPrefs, "remove", MethodType.methodType(void.class, classKey));
            mhPrefsCommit = lookup.findVirtual(classPrefs, "commit", MethodType.methodType(boolean.class));

            mhResolutionValueOf = lookup.findStatic(classResolution, "valueOf", MethodType.methodType(Enum.class, Class.class, String.class));
            mhResolutionIsSupported = lookup.findStatic(classResolution, "isSupportedValue",
                    MethodType.methodType(boolean.class, classCapturingMode, classCameraId, classResolution));
            mhDistortionValueOf = lookup.findStatic(classDistortion, "valueOf", MethodType.methodType(Enum.class, Class.class, String.class));

            isInitialized = true;
        }

        private static Object getStaticFieldValue(Class<?> clazz, String fieldName) throws Exception {
            java.lang.reflect.Field field = clazz.getDeclaredField(fieldName);
            field.setAccessible(true);
            return field.get(null);
        }
    }
}