cmake_minimum_required(VERSION 3.22.1)
project(trinetra_whisper LANGUAGES C CXX)

# Optional path to cloned ggml-org/whisper.cpp repository.
# Place whisper.cpp at <repo>/third_party/whisper.cpp or pass -DWHISPER_CPP_DIR=...
set(DEFAULT_WHISPER_DIR "${CMAKE_CURRENT_SOURCE_DIR}/../../../../../third_party/whisper.cpp")
if(NOT DEFINED WHISPER_CPP_DIR)
    set(WHISPER_CPP_DIR "${DEFAULT_WHISPER_DIR}")
endif()

add_library(trinetra_whisper SHARED
    whisper_jni.cpp
)

if(EXISTS "${WHISPER_CPP_DIR}/include/whisper.h" OR EXISTS "${WHISPER_CPP_DIR}/whisper.h")
    message(STATUS "TRINETRA: Building with whisper.cpp from ${WHISPER_CPP_DIR}")
    set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
    set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
    set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
    add_subdirectory("${WHISPER_CPP_DIR}" whisper_build)
    target_compile_definitions(trinetra_whisper PRIVATE HAS_WHISPER_CPP=1)
    target_link_libraries(trinetra_whisper PRIVATE whisper android log)
else()
    message(WARNING "TRINETRA: whisper.cpp not found at ${WHISPER_CPP_DIR}. Building JNI validation shell.")
    target_compile_definitions(trinetra_whisper PRIVATE HAS_WHISPER_CPP=0)
    target_link_libraries(trinetra_whisper PRIVATE android log)
endif()
