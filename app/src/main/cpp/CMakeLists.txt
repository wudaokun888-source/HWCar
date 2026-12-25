# 安装包自检的本地实现，产物 libhwguard.so。
# 只编 arm 两个 ABI：车机与手机都是 arm，x86 上加载失败时 Java 层会退回纯 Kotlin 判定。
cmake_minimum_required(VERSION 3.22.1)
project(hwguard C)

add_library(hwguard SHARED hwguard.c)

find_library(log-lib log)
target_link_libraries(hwguard ${log-lib})

set_target_properties(hwguard PROPERTIES
    C_STANDARD 11
    C_STANDARD_REQUIRED ON
)
