cmake_minimum_required(VERSION 3.24)
project(hcvoice LANGUAGES C CXX)
add_compile_options(-O3)
include(FetchContent)
set(TRANSCRIBE_BUILD_TESTS OFF CACHE BOOL "")
set(TRANSCRIBE_BUILD_EXAMPLES OFF CACHE BOOL "")
set(GGML_NATIVE OFF CACHE BOOL "")
set(GGML_CPU_KLEIDIAI OFF CACHE BOOL "")
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
FetchContent_Declare(engine
    URL https://codeload.github.com/anomalyco/transcribe.cpp/tar.gz/e5570b1e4584eacfb075d245366dc22a940e0f6e
    URL_HASH SHA256=bf3057dfcc8f30fb6a65037429923876ac93822a171c4ad92f56b2a7b1fd0b96
    DOWNLOAD_EXTRACT_TIMESTAMP FALSE TLS_VERIFY ON)
FetchContent_MakeAvailable(engine)
target_include_directories(transcribe PUBLIC $<BUILD_INTERFACE:${engine_SOURCE_DIR}/include>)
add_library(hcvoice SHARED voice.cpp)
target_link_libraries(hcvoice PRIVATE transcribe)
