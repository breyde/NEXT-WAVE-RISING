cmake_minimum_required(VERSION 3.22.1)
project(breyde_stems_jni LANGUAGES CXX)
set(SDENGINE_JNI ON CACHE BOOL "" FORCE)
set(SDENGINE_JNI_CLASS "com/breyde/stems/NativeEngine" CACHE STRING "" FORCE)
add_subdirectory(
    "${CMAKE_CURRENT_LIST_DIR}/../../../../third_party/demucs-android"
    "${CMAKE_CURRENT_BINARY_DIR}/demucs-engine"
)
