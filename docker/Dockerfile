# OnBeat Backing Tracks: reproducible Android build environment.
# Versions and the reasons for them: docs/adr/0003-version-pinning.md
# Why linux/amd64: docs/adr/0002-docker-build-amd64.md (Android build-tools ship x86_64-only Linux binaries).
#
# This image deliberately does NOT install SDK platforms or build-tools. AGP downloads the exact
# versions named in gradle/libs.versions.toml into the cached `android-sdk` volume on first build,
# so the SDK version is defined in one place only.

# JDK 21.0.13.1+2 (Temurin) on Ubuntu 24.04. The digest is the multi-arch index; compose selects linux/amd64.
ARG JDK_IMAGE=eclipse-temurin:21-jdk-noble@sha256:43151467884a80872f6b3683c08969a8d07188ce3d0c357da52bb7e931c350c1

FROM ${JDK_IMAGE}

# Android command-line tools 24.0 (build 17093898).
# SHA-1 matches Google's repository2-3.xml; SHA-256 computed from the same download.
ARG CMDLINE_TOOLS_URL=https://dl.google.com/android/repository/commandlinetools-linux-17093898_latest.zip
ARG CMDLINE_TOOLS_SHA256=c71a5ad028f8cd0ed744b0876beb0007f93d082a7ba3e215685bb2b6420da9d3

ARG USER_UID=1000
ARG USER_GID=1000

ENV ANDROID_HOME=/opt/android-sdk \
    ANDROID_CMDLINE_TOOLS=/opt/android-cmdline-tools \
    ANDROID_LICENSES_SEED=/opt/android-licenses \
    GRADLE_USER_HOME=/home/builder/.gradle \
    GRADLE_OPTS="-Dorg.gradle.daemon=false -Dorg.gradle.vfs.watch=false"
# Daemon off: containers are one-shot. File watching off: it fails under Rosetta ("Couldn't poll for
# events, error = 4") and gives no benefit to a one-shot build (ADR-0002).
ENV PATH="${ANDROID_CMDLINE_TOOLS}/bin:${PATH}"

RUN apt-get update \
 && apt-get install -y --no-install-recommends unzip git \
 && rm -rf /var/lib/apt/lists/*

# Command-line tools, verified by checksum, installed outside the SDK volume so image updates always apply.
RUN curl -fsSL -o /tmp/cmdline-tools.zip "${CMDLINE_TOOLS_URL}" \
 && echo "${CMDLINE_TOOLS_SHA256}  /tmp/cmdline-tools.zip" | sha256sum -c - \
 && unzip -q /tmp/cmdline-tools.zip -d /tmp/clt \
 && mv /tmp/clt/cmdline-tools "${ANDROID_CMDLINE_TOOLS}" \
 && rm -rf /tmp/cmdline-tools.zip /tmp/clt

# Non-root build user. The base image ships an `ubuntu` user on UID 1000, so remove it first.
RUN (userdel -r ubuntu 2>/dev/null || true) \
 && groupadd --gid "${USER_GID}" builder \
 && useradd --uid "${USER_UID}" --gid "${USER_GID}" --create-home --shell /bin/bash builder \
 && mkdir -p "${ANDROID_HOME}" "${ANDROID_LICENSES_SEED}" "${GRADLE_USER_HOME}" /workspace \
 && chown -R builder:builder "${ANDROID_HOME}" "${ANDROID_LICENSES_SEED}" "${GRADLE_USER_HOME}" /workspace

COPY --chmod=755 docker/entrypoint.sh /usr/local/bin/entrypoint.sh

USER builder

# Record SDK licence acceptance in a seed directory; the entrypoint copies it into the SDK volume so
# AGP's automatic SDK download never stalls on a licence prompt. Since cmdline-tools 24, `sdkmanager
# --licenses` is a no-op and acceptance is written when a package is installed, so install the small
# platform-tools package and keep only the licences. This also unpacks the Android CLI for `builder`.
# --no-metrics: opt out of Google's CLI usage collection.
RUN android --no-metrics --sdk=/tmp/licence-sdk sdk install platform-tools > /dev/null \
 && cp -r /tmp/licence-sdk/licenses "${ANDROID_LICENSES_SEED}/" \
 && rm -rf /tmp/licence-sdk \
 && ls "${ANDROID_LICENSES_SEED}/licenses" | grep -qx android-sdk-license

WORKDIR /workspace
ENTRYPOINT ["/usr/local/bin/entrypoint.sh"]
CMD ["bash"]
