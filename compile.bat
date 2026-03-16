@echo off
setlocal

set "JAVAFX=..\openjfx-21.0.9_windows-x64_bin-sdk\javafx-sdk-21.0.9\lib"
set "JACKSON=..\jackson-databind-2.1.4.jar;..\jackson-core-2.2.3.jar;..\jackson-annotations-2.0.1.jar"

if not exist out mkdir out

echo [1/2] Compiling Java sources...
javac ^
  --module-path "%JAVAFX%" ^
  --add-modules javafx.controls,javafx.graphics ^
  -cp "%JACKSON%" ^
  -d out ^
  src\model\ResourceType.java ^
  src\model\Cost.java ^
  src\model\ResourcePool.java ^
  src\model\PlayContext.java ^
  src\model\effect\CardEffect.java ^
  src\model\effect\AddEffect.java ^
  src\model\effect\ConvertEffect.java ^
  src\model\effect\UnreliableEffect.java ^
  src\model\effect\ClassSynergyEffect.java ^
  src\model\effect\TribalSynergyEffect.java ^
  src\model\effect\ThresholdEffect.java ^
  src\model\effect\LandSynergyEffect.java ^
  src\model\effect\UnitBonusEffect.java ^
  src\model\effect\WeaponsmithEffect.java ^
  src\model\effect\TravelerSupplyEffect.java ^
  src\model\effect\TravelerCountEffect.java ^
  src\model\CardRef.java ^
  src\model\Card.java ^
  src\model\CardTemplate.java ^
  src\zones\Zone.java ^
  src\zones\DrawPile.java ^
  src\zones\DiscardPile.java ^
  src\zones\Hand.java ^
  src\zones\ExilePile.java ^
  src\zones\TradingRow.java ^
  src\core\PseudoPlayer.java ^
  src\model\PseudoPlayerTemplate.java ^
  src\model\WinCondition.java ^
  src\model\WinScenario.java ^
  src\core\CardLoader.java ^
  src\core\Shop.java ^
  src\core\GameLogger.java ^
  src\core\TurnManager.java ^
  src\util\WordPredictor.java ^
  src\core\DeckManager.java ^
  src\ui\CardView.java ^
  src\ui\ZoneView.java ^
  src\ui\CompactPileView.java ^
  src\ui\CardAnimator.java ^
  src\ui\CardTooltip.java ^
  src\ui\ResourceFloater.java ^
  src\ui\DrawPileView.java ^
  src\ui\DiscardPileView.java ^
  src\ui\ExilePileView.java ^
  src\ui\HandView.java ^
  src\ui\TradingRowView.java ^
  src\ui\BuildingRowView.java ^
  src\ui\NpcPanelView.java ^
  src\ui\LandHandView.java ^
  src\ui\BuildingHandView.java ^
  src\ui\LandShopDialog.java ^
  src\ui\ConvertDialog.java ^
  src\ui\ExpandDialog.java ^
  src\ui\AttackDialog.java ^
  src\ui\TheftDialog.java ^
  src\ui\GiftDialog.java ^
  src\ui\LogView.java ^
  src\ui\GameMenuView.java ^
  src\ui\BoardView.java ^
  src\ui\MainApp.java

if %ERRORLEVEL% neq 0 (
  echo.
  echo Compilation FAILED.
  pause
  exit /b 1
)

echo [2/2] Copying resources...
if not exist out\resources mkdir out\resources
xcopy /Y /Q "resources\*.*" "out\resources\" >nul

echo.
echo Build successful. Run run.bat to launch.
