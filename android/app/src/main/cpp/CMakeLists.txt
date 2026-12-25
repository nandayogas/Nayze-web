cmake_minimum_required(VERSION 3.22.1)
project(nayze_node CXX)

# libnode.so prebuilt dari nodejs-mobile (arm64-v8a)
add_library(node SHARED IMPORTED)
set_target_properties(node PROPERTIES
    IMPORTED_LOCATION ${CMAKE_CURRENT_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}/libnode.so)

add_library(nayze_node SHARED nayze_node.cpp)
target_include_directories(nayze_node PRIVATE ${CMAKE_CURRENT_SOURCE_DIR}/include/node)
target_compile_features(nayze_node PRIVATE cxx_std_17)
target_link_libraries(nayze_node node log)
