set -eu
mkdir -p assets/python
npm pack pyodide@0.27.7 --silent
echo '89d5d952675eb08e11286e52c7238f1248ce71726e896db9703e73bef23dc343  pyodide-0.27.7.tgz' | sha256sum -c -
tar -xzf pyodide-0.27.7.tgz --strip-components=1 -C assets/python package/{pyodide.js,pyodide.asm.js,pyodide.asm.wasm,pyodide-lock.json,python_stdlib.zip}
cp runtime/runner.html assets/python/
node -e 'require("./assets/python/pyodide.js").loadPyodide().then(py=>{if(py.runPython("sum(range(7))")!==21)throw Error("Python")})'
javac --release 8 -d tests $(find plugin/stubs -name '*.java') plugin/NovaCommand.java Packs.java plugin/PackTest.java
cp tests/nova/NovaCommand.class assets/template.bin
java -cp tests tech.gulp.coder.PackTest
javac --release 8 -cp test.jar:tests -d tests plugin/RunTest.java
java -ea -cp test.jar:tests RunTest
unzip -p test.mcpack manifest.json | python3 -m json.tool
