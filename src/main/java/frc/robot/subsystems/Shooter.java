package frc.robot.subsystems;

import com.ctre.phoenix6.StatusCode;
import com.ctre.phoenix6.configs.CANcoderConfiguration;
import com.ctre.phoenix6.configs.TalonFXConfiguration;
import com.ctre.phoenix6.controls.PositionDutyCycle;
import com.ctre.phoenix6.controls.VelocityDutyCycle;
import com.ctre.phoenix6.controls.VoltageOut;
import com.ctre.phoenix6.hardware.CANcoder;
import com.ctre.phoenix6.hardware.TalonFX;
import com.ctre.phoenix6.signals.InvertedValue;
import com.ctre.phoenix6.signals.NeutralModeValue;

import edu.wpi.first.wpilibj.PneumaticsModuleType;
import edu.wpi.first.wpilibj.Solenoid;
import edu.wpi.first.wpilibj.smartdashboard.SmartDashboard;
import edu.wpi.first.wpilibj2.command.SubsystemBase;
import frc.robot.Constants;

public class Shooter extends SubsystemBase {
    
    
    private final TalonFX kRotationMotor = new TalonFX(4);
    private final TalonFX kElevationMotor = new TalonFX(5);   

    public final Solenoid kLeftChamberTankSolenoid = new Solenoid(0, PneumaticsModuleType.CTREPCM, 0); // new Solenoid(module, PneumaticsModuleType, channel);
    public final Solenoid kRightChamberTankSolenoid = new Solenoid(0, PneumaticsModuleType.CTREPCM, 1);
    public final Solenoid kSealSolenoid = new Solenoid(0, PneumaticsModuleType.CTREPCM, 2);

    private final CANcoder kRotationEncoder = new CANcoder(6);

    public boolean hasZeroedPosition = false;
    public double zeroPosition;
    public double targetElevation;
    public double globalRotation;
    public int barrelIndex = 0;
    
    //two open close (chambers)
    //two push (seal)

    private final PositionDutyCycle closedLoop = new PositionDutyCycle(0.0d).withEnableFOC(false);
    private final VoltageOut openLoop = new VoltageOut(0.0d);
    
    private double targetRotation;
    private boolean encoderReady;
            
            public Shooter() {
                
                CANcoderConfiguration rotationConfig = new CANcoderConfiguration();
                
                //TODO: Add Configs
        
                TalonFXConfiguration rotationMotorConfig = new TalonFXConfiguration();
                
                rotationMotorConfig.MotorOutput.NeutralMode = NeutralModeValue.Brake;
                rotationMotorConfig.MotorOutput.Inverted = InvertedValue.Clockwise_Positive;
        
                rotationMotorConfig.Feedback.withRemoteCANcoder(kRotationEncoder);
        
                rotationMotorConfig.Feedback.SensorToMechanismRatio = 1.0;
                
                TalonFXConfiguration elevationMotorConfig = new TalonFXConfiguration(); 
        
                elevationMotorConfig.CurrentLimits.SupplyCurrentLimit = 40;
                elevationMotorConfig.CurrentLimits.SupplyCurrentLimitEnable = true;
        
                // elevationMotorConfig.Slot0.kP = Constants.DriveConstants.PIDConstants.Drive.kDriveP;
                // elevationMotorConfig.Slot0.kI = Constants.DriveConstants.PIDConstants.Drive.kDriveI;
                // elevationMotorConfig.Slot0.kD = Constants.DriveConstants.PIDConstants.Drive.kDriveD;
        
                elevationMotorConfig.MotorOutput.NeutralMode = NeutralModeValue.Coast;
                elevationMotorConfig.MotorOutput.Inverted = InvertedValue.Clockwise_Positive;
                
                kRotationMotor.getConfigurator().apply(rotationMotorConfig);
                kElevationMotor.getConfigurator().apply(elevationMotorConfig);
        
            }
        
            /**
             * Opens Solenoid
             * @param solenoid
             */
            public void open(Solenoid solenoid) {
                solenoid.set(true);
            }
        
            /**
             * Closes Solenoid
             * @param solenoid
             */
            public void close(Solenoid solenoid) {
                solenoid.set(false);
            }
        
            /**
             * Rotates barrel "angle" amount of degrees
             * @param angle
             */
            public void rotateToNextBarrel(double angle) {
                if (!encoderReady) return;

                targetRotation += angle / 360.0;

                barrelIndex++;

                if (barrelIndex >= Constants.ShooterConstants.kBarrelCount) {
                    barrelIndex = 0;
                }

                kRotationMotor.setControl(
                    closedLoop.withPosition(targetRotation)
                );
            }
        
            public boolean synchronizeEncoder() {
                double absolutePosition = kRotationEncoder.getAbsolutePosition().getValueAsDouble();
        
                if (!Double.isFinite(absolutePosition)) {
                    return false;
                }
        
                StatusCode status = kRotationEncoder.setPosition(absolutePosition);
        
                if (!status.isOK()) {
                    return false;
                }
                targetRotation = kRotationEncoder.getPosition().getValueAsDouble();
            
            encoderReady = true;
        return true;
    }

    public boolean isReadyToFire() {
        return encoderReady && isRotated() && isElevated();
    }

    public boolean isEncoderReady() {
        return encoderReady;
    }

    /**
     * Elevates shooter to "elevation" height in meters
     * @param elevation
     */
    public void elevateShooter(double elevation){
        targetElevation = elevation;

        kElevationMotor.setControl(closedLoop.withPosition((elevation / 360.0d)));
    }
    
    /**
     * Zeroing the barrel
     */
    public void zeroBarrel() {
        if (!hasZeroedPosition) {
            double current = Math.abs(kRotationMotor.getTorqueCurrent().getValueAsDouble());

            if (current > Constants.ShooterConstants.zeroeCurrentThreshold) {
                kRotationMotor.setControl(openLoop.withOutput(0));
                kRotationMotor.setPosition(0);
                globalRotation = 0;
                // zeroPosition = kRotationMotor.getPosition().getValueAsDouble();
                hasZeroedPosition = true;
                barrelIndex = 0;
            } else {
                kRotationMotor.setControl(openLoop.withOutput(Constants.ShooterConstants.zeroVoltage));
            }

        }
    }

    // public boolean isAtPressure(double pressureThreshold) {
    //     // double pressure = pressureSensor.getPressure(); 
    //     // return pressure >= pressureThreshold;
    // }

    // public double getPressure() {
    //     return pressureSensor.getPressure();
    // }

    public boolean isRotated() {
        double currentRotation =
            kRotationMotor.getPosition().getValueAsDouble();

        return Math.abs(currentRotation - targetRotation) < 0.02;
    }

    public boolean isElevated() {
        double currentPosition = kElevationMotor.getPosition().getValueAsDouble();

        double targetPosition = (targetElevation / 360.0d);

        return Math.abs(currentPosition - targetPosition) < 0.02; // 0.02 for tolerance
    }

    public void openChamber() {
        open(kLeftChamberTankSolenoid);
        open(kRightChamberTankSolenoid);
    }

    public void closeChamber() {
        close(kLeftChamberTankSolenoid);
        close(kRightChamberTankSolenoid);
    }

    public void closeSeal() {
        close(kSealSolenoid);
    }

    public void stopMotors() {
        kRotationMotor.setControl(openLoop.withOutput(0));
        kElevationMotor.setControl(openLoop.withOutput(0));
    }

    @Override
    public void periodic() {
    
        SmartDashboard.putNumber("Shooter Rotation (degrees)", 
            kRotationMotor.getPosition().getValueAsDouble() * 360.0d);
        SmartDashboard.putNumber("Shooter Elevation", 
            kElevationMotor.getPosition().getValueAsDouble() * 360.0d);
        SmartDashboard.putBoolean("Shooter Encoder Ready", encoderReady);
        SmartDashboard.putNumber("Shooter Barrel Index", barrelIndex);
        
        SmartDashboard.putNumber(
            "CANcoder Absolute Position",
            kRotationEncoder.getAbsolutePosition().getValueAsDouble() * 360.0
        );
        SmartDashboard.putNumber(
            "CANcoder Relative Position",
            kRotationEncoder.getPosition().getValueAsDouble() * 360.0
        );
        SmartDashboard.putBoolean(
            "Shooter Encoder Ready",
            encoderReady
        );
        
    }
}

