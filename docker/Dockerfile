# TrackDeck (by Jetoh): reproducible Android build environment, in two stages.
#   build  the image for `docker compose run --rm build|test|lint` and CI. Nothing beyond what the build needs.
#   dev    build + developer tools (gh, adb) for the dev container and `docker compose run --rm dev ...`.
# Versions and the reasons for them: docs/adr/0003-version-pinning.md
# Why linux/amd64: docs/adr/0002-docker-build-amd64.md (Android build-tools ship x86_64-only Linux binaries).
#
# This image deliberately does NOT install SDK platforms or build-tools. AGP downloads the exact
# versions named in gradle/libs.versions.toml into the cached `android-sdk` volume on first build,
# so the SDK version is defined in one place only.

# JDK 21.0.13.1+2 (Temurin) on Ubuntu 24.04. The digest is the multi-arch index; compose selects linux/amd64.
ARG JDK_IMAGE=eclipse-temurin:21-jdk-noble@sha256:43151467884a80872f6b3683c08969a8d07188ce3d0c357da52bb7e931c350c1

FROM ${JDK_IMAGE} AS build

# Android command-line tools 24.0 (build 17093898).
# SHA-1 matches Google's repository2-3.xml; SHA-256 computed from the same download.
ARG CMDLINE_TOOLS_URL=https://dl.google.com/android/repository/commandlinetools-linux-17093898_latest.zip
ARG CMDLINE_TOOLS_SHA256=c71a5ad028f8cd0ed744b0876beb0007f93d082a7ba3e215685bb2b6420da9d3

# The build user's IDs. Compose passes HOST_UID/HOST_GID so files written to the bind-mounted repo are
# owned by the caller; GitHub's runner user is 1001. Docker Desktop on macOS maps ownership itself.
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

# ---------------------------------------------------------------------------------------------------
# Dev stage: the build image plus developer tools. Never used by build/test/lint or CI (spec 001, AC-19).
FROM build AS dev

# GitHub CLI 2.106.1. SHA-256 from the release's gh_2.106.1_checksums.txt.
ARG GH_VERSION=2.106.1
ARG GH_SHA256=1bbab1a7006c882dcfb729ea48dd592958b0a681b38da26692018f941955266d
# Android platform-tools 37.0.3 (adb), the stable channel. SHA-1 e1579b28... matches Google's
# repository2-3.xml; SHA-256 computed from the same download.
ARG PLATFORM_TOOLS_URL=https://dl.google.com/android/repository/platform-tools_r37.0.3-linux.zip
ARG PLATFORM_TOOLS_SHA256=214548146cadb2ca3508143d8a1d4be4c59de5bb837253e3ede89ed74cf450d1

USER root

RUN curl -fsSL -o /tmp/gh.tar.gz \
      "https://github.com/cli/cli/releases/download/v${GH_VERSION}/gh_${GH_VERSION}_linux_amd64.tar.gz" \
 && echo "${GH_SHA256}  /tmp/gh.tar.gz" | sha256sum -c - \
 && tar -xzf /tmp/gh.tar.gz -C /opt \
 && ln -s "/opt/gh_${GH_VERSION}_linux_amd64/bin/gh" /usr/local/bin/gh \
 && rm /tmp/gh.tar.gz

RUN curl -fsSL -o /tmp/platform-tools.zip "${PLATFORM_TOOLS_URL}" \
 && echo "${PLATFORM_TOOLS_SHA256}  /tmp/platform-tools.zip" | sha256sum -c - \
 && unzip -q /tmp/platform-tools.zip -d /opt \
 && rm /tmp/platform-tools.zip
ENV PATH="/opt/platform-tools:${PATH}"

USER builder
# Created here so the `gh-config` and `adb-keys` volumes start out owned by builder.
# gh keeps its token in ~/.config/gh (there is no keychain in a container): use a fine-grained token
# for this repository only. adb keeps its key pair in ~/.android, which a paired device trusts.
RUN mkdir -p /home/builder/.config/gh /home/builder/.android
