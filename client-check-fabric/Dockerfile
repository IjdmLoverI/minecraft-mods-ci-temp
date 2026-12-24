# A virtual screen for the game: Xvfb with software OpenGL. Nothing reaches the desktop of the host.
FROM eclipse-temurin:25-jdk-jammy
RUN apt-get update && apt-get install -y --no-install-recommends \
        xvfb xauth libgl1 libgl1-mesa-dri libglx-mesa0 libegl1 \
        libxrandr2 libxxf86vm1 libxi6 libxcursor1 libxtst6 libxinerama1 libx11-6 libxext6 \
        libasound2 libpulse0 libopenal1 fonts-dejavu-core procps \
    && rm -rf /var/lib/apt/lists/*
ENV LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe MESA_GL_VERSION_OVERRIDE=4.5 \
    GRADLE_USER_HOME=/gradle DISPLAY=:99
