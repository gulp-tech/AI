set -euxo pipefail
rev=74d4f5b041ad837153b0e90fc864b8290e01d8d5
mkdir llama
curl -fsSL https://codeload.github.com/ggml-org/llama.cpp/tar.gz/$rev | tar xz --strip-components=1 -C llama
sed -i '/\/\/ print the prompt token-by-token/,/\/\/ prepare a batch for the prompt/d' llama/examples/simple/simple.cpp
for abi in arm64-v8a x86_64; do
cmake -S llama -B native/$abi -G Ninja -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" -DANDROID_ABI=$abi -DANDROID_PLATFORM=android-28 -DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON -DGGML_AVX=OFF -DGGML_AVX2=OFF -DGGML_FMA=OFF -DGGML_F16C=OFF -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=Release -DCMAKE_CXX_FLAGS_RELEASE='-O2 -DNDEBUG' -DGGML_NATIVE=OFF -DGGML_OPENMP=OFF -DBUILD_SHARED_LIBS=OFF -DLLAMA_CURL=OFF -DLLAMA_BUILD_TESTS=OFF
cmake --build native/$abi --target llama-simple -j 3
mkdir -p lib/$abi
"$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip" native/$abi/bin/llama-simple -o lib/$abi/libcoder.so
done
