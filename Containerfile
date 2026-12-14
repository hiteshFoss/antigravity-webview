# Lightweight headless Android development environment (Kotlin + Jetpack Compose)
# No Android Studio, no host-side JDK/SDK installs required.

FROM docker.io/library/eclipse-temurin:17-jdk-jammy

ENV DEBIAN_FRONTEND=noninteractive \
    ANDROID_HOME=/opt/android-sdk \
    ANDROID_SDK_ROOT=/opt/android-sdk \
    GRADLE_HOME=/opt/gradle \
    GRADLE_USER_HOME=/gradle-cache

ENV CMDLINE_TOOLS_VERSION=11076708 \
    GRADLE_VERSION=8.10.2 \
    ANDROID_COMPILE_SDK=35 \
    ANDROID_BUILD_TOOLS=35.0.0

ENV PATH="${ANDROID_HOME}/cmdline-tools/latest/bin:${ANDROID_HOME}/platform-tools:${ANDROID_HOME}/build-tools/${ANDROID_BUILD_TOOLS}:${GRADLE_HOME}/bin:${PATH}"

# Minimal OS dependencies (curl/unzip for SDK & Gradle, libusb for adb USB access)
RUN apt-get update && apt-get install -y --no-install-recommends \
        ca-certificates \
        curl \
        git \
        libusb-1.0-0 \
        unzip \
        usbutils \
    && rm -rf /var/lib/apt/lists/*

# Install Android command-line tools
RUN mkdir -p "${ANDROID_HOME}/cmdline-tools" \
    && curl -fsSL "https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS_VERSION}_latest.zip" -o /tmp/cmdline-tools.zip \
    && unzip -q /tmp/cmdline-tools.zip -d "${ANDROID_HOME}/cmdline-tools" \
    && mv "${ANDROID_HOME}/cmdline-tools/cmdline-tools" "${ANDROID_HOME}/cmdline-tools/latest" \
    && rm -f /tmp/cmdline-tools.zip

# Accept SDK licenses and install only what we need for API 35 builds (supports minSdk 30+)
RUN yes | sdkmanager --licenses > /dev/null \
    && sdkmanager \
        "platform-tools" \
        "platforms;android-${ANDROID_COMPILE_SDK}" \
        "build-tools;${ANDROID_BUILD_TOOLS}" \
    && chmod -R a+rX "${ANDROID_HOME}"

# Install Gradle CLI (so projects work with or without a checked-in gradle-wrapper.jar)
RUN curl -fsSL "https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip" -o /tmp/gradle.zip \
    && unzip -q /tmp/gradle.zip -d /opt \
    && mv "/opt/gradle-${GRADLE_VERSION}" "${GRADLE_HOME}" \
    && rm -f /tmp/gradle.zip \
    && chmod -R a+rX "${GRADLE_HOME}"

# Shared cache directory (mounted as a Podman named volume at runtime)
RUN mkdir -p "${GRADLE_USER_HOME}" /workspace \
    && chmod 1777 "${GRADLE_USER_HOME}"

WORKDIR /workspace

CMD ["/bin/bash"]
