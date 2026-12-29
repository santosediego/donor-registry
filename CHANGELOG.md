# Changelog

## [0.2.0](https://github.com/santosediego/donor-registry/compare/v0.1.1...v0.2.0) (2026-12-29)


### ⚠ BREAKING CHANGES

* the API is reached under /api (for example /api/auth/login). The paths without the prefix return 404.

### Features

* serve the API under /api in the proxy ([2f802f4](https://github.com/santosediego/donor-registry/commit/2f802f484df0eff6fb3ae712232892b7ba63476a))

## [0.1.1](https://github.com/santosediego/donor-registry/compare/v0.1.0...v0.1.1) (2026-12-28)


### Bug Fixes

* change the default memory limit of the app ([10b3378](https://github.com/santosediego/donor-registry/commit/10b3378e54f330fef3291e1ab211236e5a0c1e8c))
* limit how many password hashes run at once ([a67c0ce](https://github.com/santosediego/donor-registry/commit/a67c0ce262b51237b22ab3478f33c635edf7b195))
* limit requests per address on the password routes in the proxy ([530d378](https://github.com/santosediego/donor-registry/commit/530d3784759d863d18eef6c1394dfa105c551970))

## 0.1.0 (2026-12-23)


### Features

* **address:** add Address entity ([a08f510](https://github.com/santosediego/donor-registry/commit/a08f510d8fcf361af957d77ca61613f613d9ac14))
* **address:** add Address entity and optional 1:1 with Donor ([bb71867](https://github.com/santosediego/donor-registry/commit/bb71867f49fd4a5ed28dd5a07a8fe907b1e4cb6a))
* **address:** add tb_address changeSet with donor_id foreign key ([6ff9f66](https://github.com/santosediego/donor-registry/commit/6ff9f66222a5e815c353202a3ad75d259c6b26bb))
* **auth:** add administrator creation endpoint ([41897ad](https://github.com/santosediego/donor-registry/commit/41897ad0c6545d6cf2103cf398ed43312c0cc9dd))
* **auth:** add attempt limiter for first use ([7e2e080](https://github.com/santosediego/donor-registry/commit/7e2e0807da5a1e55f9c296865109c439b4173af0))
* **auth:** add first use endpoints and administrator creation ([2ffc2c2](https://github.com/santosediego/donor-registry/commit/2ffc2c2b269c021dcc857ca54266621294e761e1))
* **auth:** add first use status and code check endpoints ([6f33fdc](https://github.com/santosediego/donor-registry/commit/6f33fdc806aa0a5c889007f4079357559f9b3293))
* **auth:** add login and logout endpoints ([7965b46](https://github.com/santosediego/donor-registry/commit/7965b46837e4336724059e028cbc74d1f43a42a8))
* **auth:** add login attempt limiter ([9e1ddcb](https://github.com/santosediego/donor-registry/commit/9e1ddcb5f100fd9c8508ba68097c2ff6b025ed6f))
* **auth:** add login, logout and session ([2f0699b](https://github.com/santosediego/donor-registry/commit/2f0699b6ae27fb189f275aaa774b75f3d62e4fa5))
* **auth:** add password hashing and credential policies ([d2c13c7](https://github.com/santosediego/donor-registry/commit/d2c13c75ce9b3345a9fef32a5b08d29709cfab64))
* **auth:** add setup code and attempt limiter ([c2b4d34](https://github.com/santosediego/donor-registry/commit/c2b4d345e5e39dee7e0fe9832502efb7b8cde6e0))
* **auth:** add setup code generation and comparison ([eba7882](https://github.com/santosediego/donor-registry/commit/eba7882f77654909a08b5b41239f037e53942117))
* **auth:** add setup code storage and startup ([a312c69](https://github.com/santosediego/donor-registry/commit/a312c69fcd5bf9b60ca0098e723d87f6be21f39c))
* **auth:** add the administrator reset command ([4d9e5f9](https://github.com/santosediego/donor-registry/commit/4d9e5f939e6663cb4fd39a20da2b8d72860dbf6d))
* **auth:** add the administrator reset command ([ad2d1d6](https://github.com/santosediego/donor-registry/commit/ad2d1d6c5fe58e8ece6e0b8275ca082fb76da159))
* **auth:** add the recovery code and password reset ([54f370f](https://github.com/santosediego/donor-registry/commit/54f370f2b3582af4f1a96083eb57c177a41dcba7))
* **auth:** add user account factory that stores only the password hash ([3bb558d](https://github.com/santosediego/donor-registry/commit/3bb558d0827224213cd4981568289fccfeab3307))
* **auth:** add user account table and entity ([dc13797](https://github.com/santosediego/donor-registry/commit/dc13797b770be76d39a126fb069efe767dd6feab))
* **auth:** add user entity and password hashing ([7da4c9f](https://github.com/santosediego/donor-registry/commit/7da4c9f6426bc557b2531a0ba2ffd41f52e78c41))
* **auth:** change the password of the logged in administrator ([163f183](https://github.com/santosediego/donor-registry/commit/163f18370ba8b80a3d61fc3f17c2e83c2b445588))
* **auth:** enable CSRF protection with the XSRF-TOKEN cookie ([bf716c1](https://github.com/santosediego/donor-registry/commit/bf716c1575f441673501ddb868559af60feb5629))
* **auth:** end the other sessions when the password changes ([3bd187a](https://github.com/santosediego/donor-registry/commit/3bd187a5575efb47dd8c260bea161a240abd2889))
* **auth:** generate a recovery code with the administrator ([966fbae](https://github.com/santosediego/donor-registry/commit/966fbae61a5440f7679440dab0be8890526c70cb))
* **auth:** let the administrator change the password ([472bba5](https://github.com/santosediego/donor-registry/commit/472bba50c2997b78e075636b0164b354c9d6fa50))
* **auth:** protect all routes by default and answer 401 in the project format ([f978fda](https://github.com/santosediego/donor-registry/commit/f978fda985aa0be06a835ecf569367e14212a45d))
* **auth:** protect routes, enable CSRF and restore security headers ([26ebca9](https://github.com/santosediego/donor-registry/commit/26ebca903fbf0cb9c1e12d3ecf6576ad4c1d0ec3))
* **auth:** reset the password with the recovery code ([cddea64](https://github.com/santosediego/donor-registry/commit/cddea643c511e5a63a06e434fc0173feb081ee4a))
* **auth:** restore security headers and keep the H2 console behind the login ([cc3f345](https://github.com/santosediego/donor-registry/commit/cc3f345e941e464f07e389bd37d3f4f48b791f07))
* **backup:** add the encrypted backup and restore ([7cdda66](https://github.com/santosediego/donor-registry/commit/7cdda6606f35f6b6d6fbb409f36a824e352806dd))
* **backup:** add the encrypted file format ([83fb254](https://github.com/santosediego/donor-registry/commit/83fb254a02636ecfe6a7a9ea06919ef54ec0d3a0))
* **backup:** export the backup ([574f6a9](https://github.com/santosediego/donor-registry/commit/574f6a91dd75b97d8aa3bcfbf2174d09f560e47c))
* **backup:** restore on a new installation ([38ab78a](https://github.com/santosediego/donor-registry/commit/38ab78ace3678d50febfebc2bb89c54f3b82f299))
* **backup:** size the backup limits from measurements ([f638b45](https://github.com/santosediego/donor-registry/commit/f638b45c0e9ff3cf2ed6b940da1fbe9ef29d1df8))
* **backup:** tell the first use screen when a restore is possible ([d515afb](https://github.com/santosediego/donor-registry/commit/d515afb8d1f91f2eef789717cef910121662f9a8))
* **csv:** add the donor CSV export ([e9713e1](https://github.com/santosediego/donor-registry/commit/e9713e1ba12b93a8daabd5455ad62244cd993d1e))
* **csv:** add the donor CSV export ([5ea1cc3](https://github.com/santosediego/donor-registry/commit/5ea1cc35a963351dc1eebc6adaf6de2a9c662e33))
* **csv:** add the donor CSV import ([9bd5a58](https://github.com/santosediego/donor-registry/commit/9bd5a58812b6bb2f9a3545c3fe42b729fe6c4025))
* **csv:** add the donor CSV reader ([737cb4a](https://github.com/santosediego/donor-registry/commit/737cb4a24428637d7591ef33a905d947ca7fe321))
* **csv:** add the donor import ([ec9b97f](https://github.com/santosediego/donor-registry/commit/ec9b97f977a84d5b77efe0914689344bcf17b399))
* **csv:** explain a spreadsheet or a wrong separator ([0a15ac3](https://github.com/santosediego/donor-registry/commit/0a15ac3d7d85b8948e9e8972c03a2333a0af1400))
* **csv:** keep the file messages free of program names ([84b5902](https://github.com/santosediego/donor-registry/commit/84b5902ee942646d0ed2720a556065812e9ca9f2))
* **deploy:** add a script that looks for personal data in the logs ([f83673d](https://github.com/santosediego/donor-registry/commit/f83673d9a5f797df20788a720cbf0e5a3c4993c3))
* **donor:** add delete donor ([6da5b4e](https://github.com/santosediego/donor-registry/commit/6da5b4e7137cbb4ff7ba79617a0fbd65dc639c00))
* **donor:** add donor DTOs with validation ([fcbef20](https://github.com/santosediego/donor-registry/commit/fcbef2031bbceba22d8d98bfd5c1d7beec83a3ab))
* **donor:** add Donor entity ([beee9ab](https://github.com/santosediego/donor-registry/commit/beee9abca4ead242d9079b8b9f33c3edc7d8452b))
* **donor:** add Donor entity ([a655447](https://github.com/santosediego/donor-registry/commit/a6554472c912ece97b016b29fcc32cc063c4e325))
* **donor:** add DonorRepository and DonorService ([73cf5ab](https://github.com/santosediego/donor-registry/commit/73cf5ab8ef30833d2662b3dc2749c19d508f9471))
* **donor:** add DonorResource with create and get by id ([a10fd1d](https://github.com/santosediego/donor-registry/commit/a10fd1dad80a7013330cc12ea4b7bd11d475cb14))
* **donor:** add DonorSummaryDTO and search query constants ([5852a7c](https://github.com/santosediego/donor-registry/commit/5852a7cf127883e3f872be726aeebe41dc5bd135))
* **donor:** add findAllPaged with name, cpf and rg search ([252780e](https://github.com/santosediego/donor-registry/commit/252780e6d29b4e909ef29c2441604d7d592aabe4))
* **donor:** add Gender, MaritalStatus and BloodType enums ([f914067](https://github.com/santosediego/donor-registry/commit/f9140678bd40ff046e177469dc876bcbf0095b60))
* **donor:** add GET /donors endpoint ([1079a42](https://github.com/santosediego/donor-registry/commit/1079a422ba5174c88e486eef0135b2b511d676fb))
* **donor:** add paged donor list with search ([a032c09](https://github.com/santosediego/donor-registry/commit/a032c09dec6a9f287b214311b66e2fae85fceb79))
* **donor:** add paged search query to DonorRepository ([6514043](https://github.com/santosediego/donor-registry/commit/65140438218295e2dd6098abaa9c8f6e9633e5ad))
* **donor:** add tb_donor table changeSet ([7fab8dd](https://github.com/santosediego/donor-registry/commit/7fab8dd5f69a0a5b143223d3af1375745fce17d9))
* **donor:** add update and delete donor ([527833f](https://github.com/santosediego/donor-registry/commit/527833f0864d16f7672d39f9d754243af8fcc995))
* **donor:** add update donor ([709355a](https://github.com/santosediego/donor-registry/commit/709355a18da6a33a33ff63792d920863b53fbadf))
* **donor:** create and get donor by id ([ab88850](https://github.com/santosediego/donor-registry/commit/ab88850921d707acee53d53eb7a1f22d29ddb8c0))
* **donor:** reject unknown enum codes in the database ([7b42c1d](https://github.com/santosediego/donor-registry/commit/7b42c1d07cdc80d2554c2418933f6fe6636f4b3c))
* **donors:** add the State enum ([df609d2](https://github.com/santosediego/donor-registry/commit/df609d2b4c664ec1bfae7d8643adb03614dc2bfd))
* **donors:** validate the address state against the 27 UFs ([d7445a3](https://github.com/santosediego/donor-registry/commit/d7445a36fc4500cf48650e23d9afffe3e9b2f166))
* **donors:** validate the address state against the 27 UFs ([ba33318](https://github.com/santosediego/donor-registry/commit/ba33318e76a185c1a90e2c4aba414f0a51150bc6))
* **exceptions:** add domain exceptions and use them in enums ([e5c62a1](https://github.com/santosediego/donor-registry/commit/e5c62a1eb1de113743fec90db405b21e98374866))
* **exceptions:** add global ResourceExceptionHandler ([78dbaf9](https://github.com/santosediego/donor-registry/commit/78dbaf989c6a0ad7cf3333d3d4ef32e19a4fbc80))
* **exceptions:** return 400 for invalid sort field ([fb8c958](https://github.com/santosediego/donor-registry/commit/fb8c958041ba2c88e45ee94059f3d169314d9d8c))
* **report:** add the donor report data ([ca32cfa](https://github.com/santosediego/donor-registry/commit/ca32cfa5592dd2a010ac6879221c10a603b87cd7))
* **report:** add the donor report data ([af080cb](https://github.com/santosediego/donor-registry/commit/af080cb30b85733593f1c34ff9f4cbf71bc275fa))
* **report:** list the ids of a search ([a186f27](https://github.com/santosediego/donor-registry/commit/a186f27c1276727726fd65c851c9b9fc64cd0391))
* **security:** limit the size of a request body ([ccd34f5](https://github.com/santosediego/donor-registry/commit/ccd34f5f335d146ee89d9cc434fb06cbde4c62f3))
* **settings:** add the entity logo ([28d02da](https://github.com/santosediego/donor-registry/commit/28d02da05d3d3022fd7aadd8d30fcb33f4a53067))
* **settings:** add the entity logo table ([a3dee4f](https://github.com/santosediego/donor-registry/commit/a3dee4f78770c20e9611850420e1e422f2d87e17))
* **settings:** add the entity settings (name, phone and email) ([9eaa145](https://github.com/santosediego/donor-registry/commit/9eaa145d29bfdb2363d6848fd8904850faf99c92))
* **settings:** add the entity settings table ([002b5a7](https://github.com/santosediego/donor-registry/commit/002b5a7d26c72ee508cbbb5095a66e8bad695003))
* **settings:** add the logo upload, download and removal ([455135a](https://github.com/santosediego/donor-registry/commit/455135a951be0cc905060d8433e1d34f0b01af86))
* **settings:** add the settings API ([57d3712](https://github.com/santosediego/donor-registry/commit/57d37127e22ca1004034ff2a4803834e5674ad48))


### Bug Fixes

* **api:** return validation errors in a stable order ([0c4f89a](https://github.com/santosediego/donor-registry/commit/0c4f89a031db95f101f005bc69777b408e91dcf0))
* **auth:** create the reset command only when a terminal is given ([229d987](https://github.com/santosediego/donor-registry/commit/229d98704e446ee86c37831b7340902818012e9f))
* **auth:** drop the passphrase hint from the minimum length message ([b0d097a](https://github.com/santosediego/donor-registry/commit/b0d097a76dee7efd9ea8377c8a32a727ca63c3b4))
* **auth:** reject the password when the stored hash is malformed ([7429752](https://github.com/santosediego/donor-registry/commit/742975261d72525c2dd915dc5e22b5f6a648de18))
* **auth:** warn with the account id for every unreadable password hash ([8125704](https://github.com/santosediego/donor-registry/commit/81257046bad7d92b4149bf81a7bd3240f6fa4345))
* **compose:** keep column values out of the PostgreSQL server log ([f8d44a1](https://github.com/santosediego/donor-registry/commit/f8d44a152dfbc48b206d4f0f97a0af63edc0b9cf))
* **csv:** refuse an oversized weight before converting it ([f03d365](https://github.com/santosediego/donor-registry/commit/f03d365d700939a2a0a371deae06ab87c6d2b335))
* **donor:** ignore punctuation in RG search ([8c88c5a](https://github.com/santosediego/donor-registry/commit/8c88c5a86a6949671f261bf53b185eae20fa0776))
* **exceptions:** return 400 for malformed query parameters ([d02bdd9](https://github.com/santosediego/donor-registry/commit/d02bdd9fd63032ac2b5cb42dd0ac93f57f4f90bb))
* hide database error details from exceptions and logs ([bd18639](https://github.com/santosediego/donor-registry/commit/bd186390e3e9243ada13c284bfe4dcc476005c55))
* **logging:** keep personal data out of nginx, PostgreSQL and app logs ([1e612c4](https://github.com/santosediego/donor-registry/commit/1e612c42670d89c6b24e33b384f25c60b6ab169d))
* **proxy:** keep the query string out of the nginx access log ([1806534](https://github.com/santosediego/donor-registry/commit/1806534b156178911e9beab2debc70403f39ec11))
* **security:** harden the API input ([2536720](https://github.com/santosediego/donor-registry/commit/2536720c12fcfeff983526df472092cdf86cc214))
* **security:** read the CSRF token only from the header ([71161fa](https://github.com/santosediego/donor-registry/commit/71161fa2194e3a8007e35fd0f8407674859e77ed))
* **security:** refuse the null character in text input ([4ed3e7c](https://github.com/santosediego/donor-registry/commit/4ed3e7cd34e86ab4ba512e6e77eabdb8158d91ce))
