cmake_minimum_required(VERSION 3.22.1)
project(mineboxrt)

add_library(mineboxrt SHARED mineboxrt.c)

find_library(log-lib log)

target_link_libraries(mineboxrt ${log-lib} dl)
