use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;
use std::fs;

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_zhmed_rustyfiles_NativeBridge_version(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    env.new_string("RustyFiles core loaded")
        .expect("couldn't create java string")
        .into_raw()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_zhmed_rustyfiles_NativeBridge_listDir(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
) -> jstring {
    let dir: String = env.get_string(&path).map(|s| s.into()).unwrap_or_default();
    let entries: Vec<String> = fs::read_dir(&dir)
        .map(|rd| {
            rd.filter_map(|e| e.ok())
                .map(|e| e.file_name().to_string_lossy().into_owned())
                .collect()
        })
        .unwrap_or_default();
    let json = serde_json::to_string(&entries).unwrap_or_else(|_| "[]".to_string());
    env.new_string(json)
        .expect("couldn't create java string")
        .into_raw()
}
