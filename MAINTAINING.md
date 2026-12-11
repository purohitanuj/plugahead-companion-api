# Maintaining this contract

The wire format is public and other companies build against it, so it changes slowly and
deliberately. This file says how.

## Versioning

- `schemaVersion` is `1`. It is the only version that exists.
- Inside v1 you may **add** response fields. Implementations must ignore fields they do not know;
  PlugAhead does.
- You may **not** remove or rename a status, a connector type, or a field's meaning without a new
  schema version.
- A breaking change ships as `schemaVersion: 2`, with a caller that keeps asking v1 apps for v1.
  An app that answers `1` must keep working.

## Changing something

1. Edit the library and, if the change is visible on the wire, `docs/CONTRACT.md` and `README.md`.
2. Update `companion-api/src/test/java/com/plugahead/companion/ContractTest.java`. The tests are
   the contract's executable form: a type the caller cannot place must be rejected, not guessed.
3. Run them:

   ```
   ./gradlew :companion-api:test :sample:assembleDebug
   ```

4. Install the sample on a phone with PlugAhead and run the flow in `README.md`. Discovery,
   a fetch, a refusal (`Example Plaza`), and an `UNKNOWN` reading.
5. Commit with a message that says what changed on the wire and why.

## Adding a connector type or status

Only for something the caller can actually act on. A new type means the caller's minimum-power
and AC/DC logic must understand it, so it is a v2 change, not an addition.

## What this repo deliberately does not contain

- No registration, keys, accounts or endpoints to call. The contract is entirely on-device.
- No SDK-side network access. A provider answers from data its own app already holds; a slow
  lookup is the provider's problem, and the caller gives up after 3 seconds.
- No write verbs. There is nothing here to start a charge, reserve, book or pay.

## Licence

Apache-2.0. Contributions are accepted under the same terms.
