@echo off
setlocal

REM Prompt the user for the directory path
set /p "directory=Enter the full path of the directory containing XML files: "

REM Check if the provided directory exists
if not exist "%directory%" (
    echo "Error: Directory does not exist."
    exit /b 1
)

REM Prompt the user for the output file path
set /p "outputFile=Enter the full path for the output file: "

REM Clear the output file if it exists
if exist "%outputFile%" (
    del "%outputFile%"
)

REM Iterate over all XML files in the directory and subdirectories
for /r "%directory%" %%f in (*.xml) do (
    echo %%f>> "%outputFile%"
)

echo "File list generated successfully in %outputFile%."

endlocal
exit /b 0
