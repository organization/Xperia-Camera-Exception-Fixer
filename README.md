# Xperia Camera Exception Fixer

### What does this module do?

Fix this issue:
```bash
[CameraProSettingMigrator] Failed to migration (Fix with AI)
java.lang.ClassCastException: jp.co.sony.mc.camera.configuration.parameters.Flash cannot be cast to java.lang.String
	at jp.co.sony.mc.camera.setting.CameraProSettingMigrator.removeInvalidSettings(CameraProSettingMigrator.java:101)
	at jp.co.sony.mc.camera.setting.CameraProSettingMigrator.migrateCameraSettings(CameraProSettingMigrator.java:91)
	at jp.co.sony.mc.camera.setting.CameraProSettingMigrator.migrate(CameraProSettingMigrator.java:50)
	at jp.co.sony.mc.camera.setting.CameraSettings.loadAll(CameraSettings.java:4201)
	at jp.co.sony.mc.camera.setting.CameraSettings.loadAll(CameraSettings.java:4189)
	at jp.co.sony.mc.camera.setting.CameraProSetting$LoadCameraSettingsTask.call(CameraProSetting.java:1007)
	at jp.co.sony.mc.camera.setting.CameraProSetting$LoadCameraSettingsTask.call(CameraProSetting.java:961)
	at java.util.concurrent.FutureTask.run(FutureTask.java:317)
	at java.util.concurrent.ThreadPoolExecutor.runWorker(ThreadPoolExecutor.java:1154)
	at java.util.concurrent.ThreadPoolExecutor$Worker.run(ThreadPoolExecutor.java:652)
	at java.lang.Thread.run(Thread.java:1563)
```

Tested on `Xperia 1 VII (71.1.A.2.119)`