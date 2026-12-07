# Impeccable upstream

- Source repository https://github.com/pbakaus/impeccable
- Claude Code plugin version `4.10.0`, upstream commit `b49177d32788f2dc585c42831d845dacf1ebed2c`
- Apache-2.0. See [LICENSE](LICENSE) and [NOTICE.md](NOTICE.md).

To update, re-copy the entire `skills/impeccable/` folder from the new plugin
version, preserving the launcher’s executable bit. Refresh `LICENSE` and
`NOTICE.md` from the upstream checkout and update this pin and the design
attribution. The launcher fetches the engine into a user cache. Keep engine
binaries and caches outside the checkout.
