@echo off
call mvnw clean package
call mvnw package -Pmac
pause