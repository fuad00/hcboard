cmake_minimum_required(VERSION 3.22)
project(hcvoice LANGUAGES C CXX)
add_compile_options(-O3)
include(FetchContent)
set(TRANSCRIBE_BUILD_TESTS OFF CACHE BOOL "")
set(TRANSCRIBE_BUILD_EXAMPLES OFF CACHE BOOL "")
set(GGML_NATIVE OFF CACHE BOOL "")
set(GGML_CPU_KLEIDIAI OFF CACHE BOOL "")
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
FetchContent_Declare(engine
    URL https://codeload.github.com/handy-computer/transcribe.cpp/tar.gz/fcdf11ce393741db1bf7a84c9d3b6d74c6684866
    URL_HASH SHA256=2549f11a50447b95db742844b0c1f7c9eb4a9fa9408aa23ff800e34aa7a1a8a2
    DOWNLOAD_EXTRACT_TIMESTAMP TRUE TLS_VERIFY ON)
FetchContent_MakeAvailable(engine)
target_include_directories(transcribe PUBLIC $<BUILD_INTERFACE:${engine_SOURCE_DIR}/include>)
add_library(hcvoice SHARED voice.cpp)
target_link_libraries(hcvoice PRIVATE transcribe)
