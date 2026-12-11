# Code and resource shrinking are enabled for release builds, while keeping
# class/member names unobfuscated for this JADX-restored source tree so stack
# traces, Fragment state restoration, and in-place upgrades stay safe.
-dontobfuscate

# 1. protobuf-javalite (3.22.3 ships no consumer rules) reflects generated
#    message instance fields by name in MessageSchema.reflectField().
-keepclassmembers class com.xx.blbl.model.proto.Dm$* extends com.google.protobuf.GeneratedMessageLite {
    <fields>;
}

# 2. AkDanmaku (1.0.3 AAR proguard.txt is empty) reflectively instantiates ECS
#    systems via EngineExtKt.createSystem(DanmakuContext) and pooled components
#    / actions via Ashley PooledEngine + GDX ReflectionPool/Pools.
-keepclasseswithmembers,allowobfuscation class com.kuaishou.akdanmaku.ecs.system.** extends com.kuaishou.akdanmaku.ecs.base.DanmakuEntitySystem {
    public <init>(com.kuaishou.akdanmaku.ecs.DanmakuContext);
}
-keepclasseswithmembers,allowobfuscation class com.kuaishou.akdanmaku.ecs.component.FilterResultComponent,com.kuaishou.akdanmaku.ecs.component.ItemDataComponent,com.kuaishou.akdanmaku.ecs.component.LayoutComponent,com.kuaishou.akdanmaku.ecs.component.action.ActionComponent {
    public <init>();
}
-keepclasseswithmembers,allowobfuscation class com.kuaishou.akdanmaku.ecs.component.action.* extends com.kuaishou.akdanmaku.ecs.component.action.Action {
    public <init>();
}

# 3. Persisted login cookies use Java ObjectInputStream/ObjectOutputStream with
#    a fixed serialVersionUID and custom readObject/writeObject methods.
-keep class com.franmontiel.persistentcookiejar.persistence.SerializableCookie {
    private static final long serialVersionUID;
    private void readObject(java.io.ObjectInputStream);
    private void writeObject(java.io.ObjectOutputStream);
}

# 4. Keep stable RayNeo adapter class descriptors so offline deployment checks
#    reliably detect RayNeo code (both to verify glasses builds and to prevent
#    false negatives if glasses code ever leaked into the TV flavor).
-keep class com.xx.blbl.rayneo.MainStereoRenderer
-keep class com.xx.blbl.rayneo.RayNeoRuntime

# 5. PICO Space Pro flavour: the spatial runtime is reached from the flavour
#    Presentation only (no direct TV/RayNeo references), so keep its entry
#    points and the shared player seam intact for release shrinking.
-keep class com.xx.blbl.pico.** { *; }
-keep interface com.xx.blbl.platform.Presentation$PlayerHost { *; }
