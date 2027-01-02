# Roadmap

Work still to be done on Cibim. What has shipped is in [`whats-new.txt`](../app/src/main/assets/whats-new.txt), and the rules the app follows are in [`CLAUDE.md`](../CLAUDE.md).

**Adding to it.** This list is shared between computers, so pull first and push straight after. Put a new item at the end of its section, in the same shape: what's asked for, how it is now, what to do, and when it's done. Don't add one that's here already; add to it instead. Take an item out in the commit that ships it. The repo is public, so no real names, amounts, card numbers or receipts.

**Design first** means it's drawn as a Proposal on the screens file and approved before it's built.

## To do

### Small things

- Letting a grocery item be moved to another group by hand, remembered for that product. Worth deciding once the new groups have been used for a while. Design first.
- Checking for a newer version by hand. Cibim asks GitHub once every 20 hours at most, so a release just after it looked stays unseen. A row at the end of Settings asks there and then, and says when it last looked. Drawn as a Proposal on the Settings page of the screens file on 2027-01-02, waiting for the owner.

## To see on a real phone

Built, but only tried on the emulator or with made-up text.

- How the bank words a cancelled or declined payment. The words the app looks for are a guess. Copy one from Not read on To confirm.
- A payment by instalment card whose notification has a cashback line: one wasn't read in November 2026. 1.2.0 was meant to fix it, but that hasn't been confirmed.
- Receipts from more shops: other tills may print their rows differently.
- A receipt from a picture of its QR code, with a real screenshot or photo from the phone's own gallery.
- The tours' pages reworded in 1.12.0, in Azerbaijani: only the English ones were looked at on screen.
- The widget picker's previews (Android 12 and up), and Home's notice when a backup is overdue.
- Onboarding's notification question (Android 13 and up), and restoring from Drive during onboarding.

## Later

In this order, once the list above is done. The owner set it on 2026-12-19.

1. **Wear OS.** Talk it through before designing anything. It shouldn't be the phone app again: more of a helper to it, or mostly for information.
2. **The iOS version.** The friend's app is on the App Store now, about 90% the same as this one, with a glass design, AI features on the user's own Claude, ChatGPT or Gemini account, and a few other things. The owner agreed that it can differ from this one.
   The goal that matters most is moving someone's data from either app to the other, by export and import. This repo settles how, and the iOS app then follows. Good ideas go both ways too. It needs access to its code, which isn't public: ask the owner whether they have it. Then:
   - see whether anything in it belongs here,
   - find what would stop someone moving from one app to the other, in either direction: the database (version 11 here), the backup's layout, the CSV, and how icons and colours are stored. What has to match is in [`ios.md`](ios.md).
3. **Google Play.** The last step. The owner needs a developer account first and wants help getting one; signing up, paying and identity checks are theirs to do. Then look at:
   - Play's current rules for a new account, and for an app that reads notifications,
   - the signing key: whether Play can use the one the installed app has, so it can update in place, and an OAuth client for Play's key if that's a different one, or Drive sign-in breaks,
   - the notice about a newer version, which sends people to GitHub and shouldn't be in a Play build.

On hold: **a bank loan from a screenshot** of its page in the bank's app.
