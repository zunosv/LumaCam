cmake_minimum_required(VERSION 3.22)
project(luma)
add_library(luma SHARED bridge.cpp)
target_link_libraries(luma jnigraphics)
