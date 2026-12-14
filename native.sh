set -euxo pipefail
rev=74d4f5b041ad837153b0e90fc864b8290e01d8d5
mkdir llama
curl -fsSL https://codeload.github.com/ggml-org/llama.cpp/tar.gz/$rev | tar xz --strip-components=1 -C llama
sed -i '/\/\/ print the prompt token-by-token/,/\/\/ prepare a batch for the prompt/d' llama/examples/simple/simple.cpp
cmake -S llama -B native -G Ninja -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-28 -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=Release -DCMAKE_CXX_FLAGS_RELEASE='-O2 -DNDEBUG' -DGGML_NATIVE=OFF -DGGML_OPENMP=OFF -DBUILD_SHARED_LIBS=OFF -DLLAMA_CURL=OFF -DLLAMA_BUILD_TESTS=OFF
cmake --build native --target llama-simple -j 3
mkdir -p lib/arm64-v8a
"$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip" native/bin/llama-simple -o lib/arm64-v8a/libcoder.so
