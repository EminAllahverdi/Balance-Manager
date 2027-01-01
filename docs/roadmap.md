# Roadmap

Work still to be done on Cibim. What has shipped is in [`whats-new.txt`](../app/src/main/assets/whats-new.txt), and the rules the app follows are in [`CLAUDE.md`](../CLAUDE.md).

**Adding to it.** This list is shared between computers, so pull first and push straight after. Put a new item at the end of its section, in the same shape: what's asked for, how it is now, what to do, and when it's done. Don't add one that's here already; add to it instead. Take an item out in the commit that ships it. The repo is public, so no real names, amounts, card numbers or receipts.

**Design first** means it's drawn as a Proposal on the screens file and approved before it's built.

## To do

### Grocery items land in the right group

*Asked for on 2027-01-02. A fix. No design needed, unless items can be moved by hand (see below).*

**Asked for:** the Groceries report should show what the money really went on. Now most items fall under Other.

**Now:** `groupOf` in `core/model/.../Receipts.kt` looks for a short list of words in an item's name.

- The list is too short. Of 77 ordinary product names tried, picked to look for gaps, 63 came out as Other: dana əti, göbələk, çiyələk, nar, ketçup, bal, spagetti, qoz, qaymaq, salami and so on.
- The first group with a match wins, and a word matches the start of a longer one, so some items land in the wrong group: şokolad is under Drinks (`sok`, juice), limonad under Fruit and vegetables (`limon`), diş pastası, which is toothpaste, under Staples (`pasta`), and bezelye, peas, under Household (`bez`).
- An item's group is saved with the receipt, so better words alone wouldn't change receipts already scanned.

**To do:**

- Add many more words in Azerbaijani, Russian and English, common brands included, since a till often prints only the brand.
- Let the longest matching word win, whichever group it's in, so şokolad beats sok and limonad beats limon.
- Work the groups of saved receipts out again after an update, so past months are right too.
- Look at whether a group is missing, such as sauces, frozen food, personal care or baby things. A new group needs an icon, a colour and both languages. It also changes the accountant snapshot, so update its saved copy, and its guide and format if the section changes.
- Worth deciding: letting an item be moved to another group by hand, remembered for that product. That part is design first.

**Done when:** the owner's own receipts leave only odd items under Other, and every wrong example above is a test.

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

### Closing + asks only when there's something to lose

*Asked for on 2027-01-02. A fix. No design needed.*

**Asked for:** opening and closing + shouldn't ask about discarding when the user has done nothing.

**Now:** `hasUnsaved` in `QuickAddViewModel.kt` compares the typed fields with how they were when + opened. Picking a category fills in its usual shop after that, and the app counts its own shop as typed. So it asks with nothing typed, after:

- opening + from a category on the widget and closing it,
- picking a category that has a usual shop, even after going Back to the grid.

Opening + on its grid and closing it straight away doesn't ask in the code. If that's seen on a phone, there's a second cause to find.

**To do:**

- Never count what the app filled in by itself: shop, sub-category, person, account, or the amount when paying someone back.
- Count what the user did: typed, or picked something themselves.
- To settle: whether picking a category and nothing else should ask. Today it does only when the category has a usual shop.
- Check the same on every way in: +, each widget, the launcher shortcuts, voice, a reminder, a bank payment, and editing an entry.

**Done when:** each way in closes without asking when untouched, still asks after one change, and tests cover both.

### Small things

- Undo is worded two ways in Azerbaijani: Geri al on Accounts, Geri qaytar on To confirm and in +. Pick one.
- `docs/ios.md` says there are 163 boards. There are 201.

## To see on a real phone

Built, but only tried on the emulator or with made-up text.

- How the bank words a cancelled or declined payment. The words the app looks for are a guess. Copy one from Not read on To confirm.
- A payment by instalment card whose notification has a cashback line: one wasn't read in November 2026. 1.2.0 was meant to fix it, but that hasn't been confirmed.
- Receipts from more shops: other tills may print their rows differently.
- The tours' pages reworded in 1.12.0, in Azerbaijani: only the English ones were looked at on screen.
- The widget picker's previews (Android 12 and up), and Home's notice when a backup is overdue.
- Onboarding's notification question (Android 13 and up), and restoring from Drive during onboarding.

## Later

- **A bank loan from a screenshot** of its page in the bank's app. On hold.
- **Wear OS.** Very last.
