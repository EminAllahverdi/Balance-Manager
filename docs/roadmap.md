# Roadmap

Work still to be done on Cibim. What has shipped is in [`whats-new.txt`](../app/src/main/assets/whats-new.txt), and the rules the app follows are in [`CLAUDE.md`](../CLAUDE.md).

**Adding to it.** This list is shared between computers, so pull first and push straight after. Put a new item at the end of its section, in the same shape: what's asked for, how it is now, what to do, and when it's done. Don't add one that's here already; add to it instead. Take an item out in the commit that ships it. The repo is public, so no real names, amounts, card numbers or receipts.

**Design first** means it's drawn as a Proposal on the screens file and approved before it's built.

## To do

### Add a receipt from a picture of its QR code

*Asked for on 2027-01-02. Design first: the Add a receipt sheet changes.*

**Asked for:** when the receipt or its QR code is already a picture in the gallery, pick it, rather than typing the fiscal ID.

**Now:** most of it is there since 1.12.0, but nothing says so. Read a photo of it looks for a QR code in the picture first and asks e-kassa for the receipt, but its caption says "For one the tax service doesn't have yet". A picture holding nothing but the QR code hasn't been tried. If e-kassa doesn't answer, the app tries to read items off that picture and says it found none, which hides the real reason.

**To do:**

- Give it a row of its own in Add a receipt, such as QR code from a picture, and reword the photo row so the two are easy to tell apart.
- With a code but no answer, say what happened (no connection, not found yet, refused) and offer its page or a photo, as scanning does.
- With no code in the picture, say so, and offer to read it as a photo or type the ID.
- Try a screenshot, a cropped code, a small or tilted one, and a picture with two codes.

**Done when:** a screenshot of a QR code alone brings in the whole receipt without typing anything.

### The Debts tour's Show me goes inside

*Asked for on 2026-12-19. Design first.*

**Asked for:** more than one step. It should go into Loans & debts and show a bit more.

**Now:** one step, which lights the Loans & debts row on Accounts and ends there. Show me stays on the one screen a tour opens (`Tour.place` in `TourContent.kt`).

**To do:**

- Let Show me move to another screen between steps.
- After the row on Accounts, open Loans & debts and light what matters there: New loan or debt, the kinds in the Add sheet, and paying someone back.
- It has to make sense with no debts yet, and it still never changes anything.

**Done when:** it walks from Accounts into Loans & debts and back out, in both languages, with and without debts.

### The Reports tour's Show me covers Spending and Groceries

*Asked for on 2026-12-19. Design first.*

**Asked for:** Spending and Groceries as two steps, and another in Groceries for adding a receipt, by QR code or the other ways.

**Now:** one step, which lights the row of tabs.

**To do:**

- A step on Spending, one that switches to Groceries, and one on Add a receipt there that names the ways to add one.
- It needs the same moving between steps as the Debts tour, so build them together.
- Add a receipt from a picture of its QR code, above, changes that sheet. Do it first, or this step has to be reworded.

**Done when:** it shows both reports and where a receipt is added, in both languages.

### Small things

- Letting a grocery item be moved to another group by hand, remembered for that product. Worth deciding once the new groups have been used for a while. Design first.

## To see on a real phone

Built, but only tried on the emulator or with made-up text.

- How the bank words a cancelled or declined payment. The words the app looks for are a guess. Copy one from Not read on To confirm.
- A payment by instalment card whose notification has a cashback line: one wasn't read in November 2026. 1.2.0 was meant to fix it, but that hasn't been confirmed.
- Receipts from more shops: other tills may print their rows differently.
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
