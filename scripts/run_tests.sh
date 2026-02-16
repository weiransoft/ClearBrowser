#!/bin/bash

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"
APK_PATH="$PROJECT_DIR/app/build/outputs/apk/debug/app-debug.apk"
LOG_FILE="$PROJECT_DIR/test_results/test_log_$(date +%Y%m%d_%H%M%S).txt"

mkdir -p "$PROJECT_DIR/test_results"

echo "========================================" | tee -a "$LOG_FILE"
echo "ClearBrowser 自动化测试" | tee -a "$LOG_FILE"
echo "时间: $(date)" | tee -a "$LOG_FILE"
echo "========================================" | tee -a "$LOG_FILE"

echo "" | tee -a "$LOG_FILE"
echo "[1/5] 检查设备连接..." | tee -a "$LOG_FILE"
DEVICE_COUNT=$(adb devices | grep -v "List" | grep -c "device")
if [ "$DEVICE_COUNT" -eq 0 ]; then
    echo "错误: 未检测到设备，请连接设备后重试" | tee -a "$LOG_FILE"
    echo "提示: 确保 USB 调试已开启，并授权此电脑调试" | tee -a "$LOG_FILE"
    exit 1
fi
echo "已检测到 $DEVICE_COUNT 个设备" | tee -a "$LOG_FILE"
adb devices | tee -a "$LOG_FILE"

echo "" | tee -a "$LOG_FILE"
echo "[2/5] 构建测试 APK..." | tee -a "$LOG_FILE"
cd "$PROJECT_DIR"
./gradlew assembleDebug 2>&1 | tee -a "$LOG_FILE"
if [ $? -ne 0 ]; then
    echo "错误: 构建失败" | tee -a "$LOG_FILE"
    exit 1
fi

echo "" | tee -a "$LOG_FILE"
echo "[3/5] 安装 APK..." | tee -a "$LOG_FILE"
adb install -r "$APK_PATH" 2>&1 | tee -a "$LOG_FILE"
if [ $? -ne 0 ]; then
    echo "错误: 安装失败" | tee -a "$LOG_FILE"
    exit 1
fi

echo "" | tee -a "$LOG_FILE"
echo "[4/5] 清除旧日志并启动监控..." | tee -a "$LOG_FILE"
adb logcat -c

echo "" | tee -a "$LOG_FILE"
echo "[5/5] 启动应用并监控日志..." | tee -a "$LOG_FILE"
echo "按 Ctrl+C 停止监控" | tee -a "$LOG_FILE"
echo "" | tee -a "$LOG_FILE"

adb shell am start -n 'com.clearbrowser.debug/com.clearbrowser.ui.browser.BrowserActivity'

adb logcat -v time \
    | grep -E "ClearBrowser|SecureWebView|AdBlocker|MaliciousLink|TrackingBlocker|SyncWorker|TestRunner" \
    | tee -a "$LOG_FILE"
