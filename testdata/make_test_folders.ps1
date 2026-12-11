$Root = Join-Path (Split-Path -Parent $PSScriptRoot) "test-data"
if (Test-Path $Root) { Remove-Item -Recurse -Force $Root }
$dirs = "Documents\Clients\Smith","Documents\Clients\Jones","Documents\Taxes\2025","Documents\School\Physics",
        "Documents\School\History","Documents\Recipes","Pictures\Vacations","Desktop","Downloads",
        "Desktop\Maui vacation","Desktop\old stuff","Desktop\my-app"
foreach ($dir in $dirs) { New-Item -ItemType Directory -Force -Path (Join-Path $Root $dir) | Out-Null }
$files = "Documents\Clients\Smith\Smith_contract.pdf","Documents\Clients\Jones\Jones_quote.pdf",
         "Documents\Taxes\2025\W2_2025.pdf","Documents\Taxes\2025\taxes_receipts.xlsx",
         "Documents\School\Physics\physics_lab1.docx","Documents\School\History\history_essay.docx",
         "Documents\Recipes\lasagna_recipe.txt","Pictures\Vacations\hawaii_beach.jpg",
         "Desktop\Smith_invoice_March.pdf","Desktop\physics_lab3_report.docx","Desktop\banana_bread_recipe.txt",
         "Desktop\taxes_2025_1099.pdf","Desktop\history_notes.docx","Desktop\IMG_20251102_101500.jpg",
         "Downloads\Jones_invoice.pdf","Downloads\setup_v2.exe","Downloads\random_meme.png",
         "Desktop\Maui vacation\beach1.jpg","Desktop\Maui vacation\beach2.jpg","Desktop\old stuff\thing.txt",
         "Desktop\my-app\package.json"
foreach ($file in $files) { New-Item -ItemType File -Force -Path (Join-Path $Root $file) | Out-Null }
Set-Content -Path (Join-Path $Root "Documents\Clients\Smith\Smith_invoice_March.pdf") -Value "already taken"
$old = (Get-Date).AddMinutes(-2)
Get-ChildItem -Recurse $Root | ForEach-Object { $_.LastWriteTime = $old }
Write-Host "Sample folders ready in $Root"
Write-Host "In the app: remove the default folders, then add"
Write-Host "  Messy folders: $Root\Desktop"
Write-Host "                 $Root\Downloads"
Write-Host "  Sort into:     $Root\Documents"
Write-Host "                 $Root\Pictures"
