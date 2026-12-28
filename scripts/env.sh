# Load once per terminal: source scripts/env.sh
# Finds Java 17 and the Android SDK in their usual places. Set JAVA_HOME or ANDROID_HOME yourself to override.
if [ -z "$JAVA_HOME" ]; then
    for candidate in /opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home /usr/local/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home \
            /usr/lib/jvm/java-17-openjdk-amd64 /usr/lib/jvm/java-17-openjdk "/Applications/Android Studio.app/Contents/jbr/Contents/Home"; do
        if [ -d "$candidate" ]; then export JAVA_HOME="$candidate"; break; fi
    done
fi
if [ -z "$ANDROID_HOME" ]; then
    for candidate in "$HOME/Library/Android/sdk" "$HOME/Android/Sdk"; do
        if [ -d "$candidate" ]; then export ANDROID_HOME="$candidate"; break; fi
    done
fi
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
