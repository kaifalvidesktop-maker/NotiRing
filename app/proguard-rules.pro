# NotiRing release rules. Manifest components (services, activities, receivers) are kept automatically.
-keepattributes *Annotation*,Signature
# Notification access service must keep its name so Android can rebind it.
-keep class com.codone.notiring.NotiListener { *; }
-keep class com.codone.notiring.MuteTile { *; }
