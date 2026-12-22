# Reglas de ProGuard/R8 del módulo app.

# Protobuf lite localiza por reflexión los campos de los mensajes oneof
# (por ejemplo, payload_ en ServerMessage). R8 no debe eliminarlos ni renombrarlos.
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite {
    <fields>;
}
