# fivee-pipeline

Downloads data from [5etools-src](https://github.com/5etools-mirror-3/5etools-src) and converts it into the database used by the app.

```bash
uv run fivee upstream-version   # latest upstream version
uv run fivee build               # build the database and release files in build/, and the app asset
uv run fivee verify              # publish gates on the last build
uv run pytest                   # tests
```
