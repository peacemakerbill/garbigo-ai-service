# Email templates

Every email the assistant sends is built from HTML files in `src/main/resources/templates/email`. Nothing about the
look of an email is written in Java, so a designer can change it without touching code.

## Layout of the folder

```
templates/email/
  letter.html        a personal letter with a quiet header
  document.html      a coloured band, for a document sent as an email
  report.html        a coloured band, for a report
  notice.html        a coloured band that follows the tone (success, warning, danger)
  partials/
    open.html        page head, grey page and the white card
    close.html       end of the card and the page
    header-letter.html, header-band.html
    body.html        the message
    details.html     the key facts table
    attachments.html one card for each attached file
    signature.html   the sign off from the person's settings
    footer.html      who sent it and how to get help
    logo-large.html, logo-band.html, logo-small.html
    paragraph.html, list.html, strong.html, link.html   pieces of the message text
```

A layout file only lists the parts it uses, in order. To change how every email ends, edit `partials/footer.html`.
To make the report layout different from the document one, edit `report.html` and `document.html` separately.

## The template language

| Write | It does |
| --- | --- |
| `{{name}}` | Writes a value, with `&`, `<`, `>` and quotes made safe. Use this by default. |
| `{{{name}}}` | Writes a value as it is. Only for HTML the service has already made safe, such as `bodyHtml`. |
| `{{#if name}} ... {{else}} ... {{/if}}` | Shows a part when the value is set. `{{else}}` is optional. |
| `{{#unless name}} ... {{/unless}}` | Shows a part when the value is not set. |
| `{{#each list}} ... {{/each}}` | Repeats a part for each item. Inside, the fields of the item come first. |
| `{{> partials/footer}}` | Puts another file here. |
| `{{! a note }}` | A comment. It is not written. |

Each line of a file is trimmed and the lines are joined with nothing in between, so keep a sentence on one line.
A name with no value writes nothing.

## Values a template can use

Colours and type, taken from the document design the person picked: `page`, `card`, `ink`, `muted`, `rule`, `tint`,
`accent`, `accentInk`, `band`, `onBand`, `font`, `colorScheme`.

The email: `subject`, `preheader`, `brand`, `kicker`, `heading`, `headingOrSubject`, `bodyHtml`, `signature`,
`signatureHtml`, `senderName`, `senderEmail`, `footerNote`, `supportEmail`, `logo` (true when the logo is shown) and
`logoCid`.

Lists: `details` (each item has `label`, `valueHtml` and `last`) and `attachments` (each item has `kind`, `name` and
`size`).

## The logo

The logo is `src/main/resources/brand/garbigo-logo.png`. It is sent inside the email, not linked, so mail programs show it
without asking to load images. Replace the file to change it, and keep it square. Administrators can switch it off with
the setting "Show the Garbigo logo".

## Adding a layout

1. Add `templates/email/yourlayout.html` that includes the parts it needs.
2. Add its name to `TEMPLATES` in `EmailTemplates.java`. The settings screens and the assistant pick it up from there.

The plain text version of an email is still written in `EmailTemplates.java`, because it has no markup.
