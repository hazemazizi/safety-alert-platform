# Progress

## Step 0: first commit
Done:
- Repo-only commit identity, `.gitignore` additions, `.gitattributes` (LF, CRLF for Windows scripts), README stub.
- Memory limits for the 8 GB PC: Maven (`.mvn/jvm.config`) and the test JVM (`pom.xml`) get a 256 MB heap each.

Checked:
- `scripts\test.ps1`: 11 tests run, 0 failures, 0 errors.
- `.data/` and `target/` are ignored; nothing tracked under `.data/`, `target/` or `.github/modernize/`.
