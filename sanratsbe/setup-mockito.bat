@echo off
REM Setup Mockito Extensions for Java 23 Compatibility
REM Run this from the sanratsbe folder

echo ========================================
echo Setting up Mockito extensions for Java 23
echo ========================================
echo.

REM Create mockito-extensions folder for each service
echo Creating mockito-extensions folders...

mkdir common\src\test\resources\mockito-extensions 2>nul
mkdir employee-service\src\test\resources\mockito-extensions 2>nul
mkdir leave-service\src\test\resources\mockito-extensions 2>nul
mkdir attendance-service\src\test\resources\mockito-extensions 2>nul
mkdir payroll-service\src\test\resources\mockito-extensions 2>nul
mkdir tabepm-service\src\test\resources\mockito-extensions 2>nul

REM Create MockMaker file for each service
echo Creating MockMaker configuration files...

echo subclass> common\src\test\resources\mockito-extensions\org.mockito.plugins.MockMaker
echo subclass> employee-service\src\test\resources\mockito-extensions\org.mockito.plugins.MockMaker
echo subclass> leave-service\src\test\resources\mockito-extensions\org.mockito.plugins.MockMaker
echo subclass> attendance-service\src\test\resources\mockito-extensions\org.mockito.plugins.MockMaker
echo subclass> payroll-service\src\test\resources\mockito-extensions\org.mockito.plugins.MockMaker
echo subclass> tabepm-service\src\test\resources\mockito-extensions\org.mockito.plugins.MockMaker

echo.
echo ========================================
echo Done! Mockito extensions created for all services.
echo ========================================
echo.
echo Next steps:
echo   1. Make sure all pom.xml files are replaced with Java 23 versions
echo   2. Run: mvn clean install
echo   3. Run tabepm-service: cd tabepm-service ^&^& mvn spring-boot:run -Dspring-boot.run.profiles=dev
echo.
pause