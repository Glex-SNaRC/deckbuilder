@echo off
setlocal

set "JAVAFX=..\openjfx-21.0.9_windows-x64_bin-sdk\javafx-sdk-21.0.9\lib"
set "JACKSON=..\jackson-databind-2.1.4.jar;..\jackson-core-2.2.3.jar;..\jackson-annotations-2.0.1.jar"

java ^
  --module-path "%JAVAFX%" ^
  --add-modules javafx.controls,javafx.graphics ^
  -cp "out;%JACKSON%" ^
  -Dcards.json=resources/cards.json ^
  -Dbase.deck=resources/base_deck.json ^
  -Dbase.shop=resources/base_shop.json ^
  ui.MainApp

if %ERRORLEVEL% neq 0 pause
