# Contributing

## Build & test

```bash
./build.sh    # pure JDK 17 javac; main->build/classes; test->build/test-classes; runs SelfTest
./ci.sh       # clean + build + test
./run.sh      # launch Swing UI
```

- Java 17. No external runtime deps. `-Xlint:all -Werror`. 
- Source in `src/`; tests in `tests/`; sprints/docs in `designDocs/`. 
- Keep core (`math/mesh/scene/edit/io`) free of AWT/Swing. 
- **No shading/shadows/materials/lights/shader pipeline.** 
- `Mesh.rebuild()` after structural edits; CCW; **Z-up**. 
- Add `SelfTest` checks for new logic; checks must be able to fail. 
