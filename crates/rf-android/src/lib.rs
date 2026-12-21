use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;
use serde::Serialize;
use std::fs;
use std::path::Path;

#[derive(Serialize)]
struct FileEntry {
    name: String,
    is_dir: bool,
    is_hidden: bool,
    size: u64,
    ext: String,
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_zhmed_rustyfiles_NativeBridge_version(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    env.new_string("RustyFiles")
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
    let mut entries: Vec<FileEntry> = fs::read_dir(&dir)
        .map(|rd| {
            rd.filter_map(|e| e.ok())
                .map(|e| {
                    let name = e.file_name().to_string_lossy().into_owned();
                    let is_hidden = name.starts_with('.');
                    let meta = e.metadata().ok();
                    let is_dir = meta.as_ref().map(|m| m.is_dir()).unwrap_or(false);
                    let size = if is_dir {
                        0
                    } else {
                        meta.as_ref().map(|m| m.len()).unwrap_or(0)
                    };
                    let ext = if is_dir {
                        String::new()
                    } else {
                        Path::new(&name)
                            .extension()
                            .map(|s| s.to_string_lossy().to_lowercase())
                            .unwrap_or_default()
                    };
                    FileEntry {
                        name,
                        is_dir,
                        is_hidden,
                        size,
                        ext,
                    }
                })
                .collect()
        })
        .unwrap_or_default();

    // Folders first, then alphabetical (case-insensitive)
    entries.sort_by(|a, b| {
        b.is_dir
            .cmp(&a.is_dir)
            .then_with(|| a.name.to_lowercase().cmp(&b.name.to_lowercase()))
    });

    let json = serde_json::to_string(&entries).unwrap_or_else(|_| "[]".to_string());
    env.new_string(json)
        .expect("couldn't create java string")
        .into_raw()
}
