@echo off
setlocal

set "JACKSON=..\jackson-databind-2.1.4.jar;..\jackson-core-2.2.3.jar;..\jackson-annotations-2.0.1.jar"

echo Building name dictionary from "misc\input example.txt"...
java -cp "out;%JACKSON%" util.WordPredictor "misc/input example.txt" resources/name_predictor.json

if %ERRORLEVEL% neq 0 (
  echo.
  echo FAILED. Make sure compile.bat has been run first.
  pause
  exit /b 1
)

echo.
echo Done. resources\name_predictor.json updated.
