cmake_minimum_required(VERSION 3.22.1)
project(axiomcam)
add_library(axiom_cam SHARED camera.cpp)
target_compile_features(axiom_cam PRIVATE cxx_std_17)
target_compile_options(axiom_cam PRIVATE -O3 -Wall)
target_link_libraries(axiom_cam jnigraphics)
# Keep 32-bit and 64-bit ELF load segments consistent on 16 KB page systems.
target_link_options(axiom_cam PRIVATE "-Wl,-z,max-page-size=16384")
