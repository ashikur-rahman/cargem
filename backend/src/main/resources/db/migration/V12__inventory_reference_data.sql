-- V12: reference data so the application is usable on first run.
--
-- Staff should not have to populate a make/model catalogue before entering their first vehicle, and
-- a free-text make would make the make/model filters and the dashboard grouping meaningless. These
-- are the makes and models a UK forecourt actually sees; more can be added through the UI later.
--
-- Idempotent (ON CONFLICT DO NOTHING) so re-running against an existing environment is safe.

INSERT INTO vehicle_makes (name) VALUES
    ('Audi'), ('BMW'), ('Citroen'), ('Dacia'), ('Fiat'), ('Ford'), ('Honda'),
    ('Hyundai'), ('Jaguar'), ('Kia'), ('Land Rover'), ('Mazda'), ('Mercedes-Benz'),
    ('Mini'), ('Mitsubishi'), ('Nissan'), ('Peugeot'), ('Renault'), ('Seat'),
    ('Skoda'), ('Suzuki'), ('Tesla'), ('Toyota'), ('Vauxhall'), ('Volkswagen'), ('Volvo')
ON CONFLICT (name) DO NOTHING;

-- A representative model set per make. Enough for realistic data; the list grows through the UI.
INSERT INTO vehicle_models (make_id, name, body_type)
SELECT m.id, v.model, v.body
FROM (VALUES
    ('Audi','A1','HATCHBACK'), ('Audi','A3','HATCHBACK'), ('Audi','A4','SALOON'),
    ('Audi','Q3','SUV'), ('Audi','Q5','SUV'),
    ('BMW','1 Series','HATCHBACK'), ('BMW','3 Series','SALOON'), ('BMW','5 Series','SALOON'),
    ('BMW','X1','SUV'), ('BMW','X3','SUV'),
    ('Citroen','C3','HATCHBACK'), ('Citroen','C4','HATCHBACK'), ('Citroen','Berlingo','MPV'),
    ('Dacia','Sandero','HATCHBACK'), ('Dacia','Duster','SUV'),
    ('Fiat','500','HATCHBACK'), ('Fiat','Panda','HATCHBACK'),
    ('Ford','Fiesta','HATCHBACK'), ('Ford','Focus','HATCHBACK'), ('Ford','Kuga','SUV'),
    ('Ford','Puma','SUV'), ('Ford','Transit','VAN'),
    ('Honda','Civic','HATCHBACK'), ('Honda','Jazz','HATCHBACK'), ('Honda','CR-V','SUV'),
    ('Hyundai','i10','HATCHBACK'), ('Hyundai','i20','HATCHBACK'), ('Hyundai','i30','HATCHBACK'),
    ('Hyundai','Tucson','SUV'),
    ('Jaguar','XE','SALOON'), ('Jaguar','XF','SALOON'), ('Jaguar','F-Pace','SUV'),
    ('Kia','Picanto','HATCHBACK'), ('Kia','Ceed','HATCHBACK'), ('Kia','Sportage','SUV'),
    ('Land Rover','Discovery Sport','SUV'), ('Land Rover','Range Rover Evoque','SUV'),
    ('Mazda','2','HATCHBACK'), ('Mazda','3','HATCHBACK'), ('Mazda','CX-5','SUV'),
    ('Mercedes-Benz','A-Class','HATCHBACK'), ('Mercedes-Benz','C-Class','SALOON'),
    ('Mercedes-Benz','E-Class','SALOON'), ('Mercedes-Benz','GLA','SUV'),
    ('Mini','Hatch','HATCHBACK'), ('Mini','Countryman','SUV'),
    ('Mitsubishi','Outlander','SUV'), ('Mitsubishi','L200','PICKUP'),
    ('Nissan','Micra','HATCHBACK'), ('Nissan','Qashqai','SUV'), ('Nissan','Juke','SUV'),
    ('Peugeot','208','HATCHBACK'), ('Peugeot','308','HATCHBACK'), ('Peugeot','3008','SUV'),
    ('Renault','Clio','HATCHBACK'), ('Renault','Captur','SUV'), ('Renault','Zoe','HATCHBACK'),
    ('Seat','Ibiza','HATCHBACK'), ('Seat','Leon','HATCHBACK'), ('Seat','Ateca','SUV'),
    ('Skoda','Fabia','HATCHBACK'), ('Skoda','Octavia','ESTATE'), ('Skoda','Kodiaq','SUV'),
    ('Suzuki','Swift','HATCHBACK'), ('Suzuki','Vitara','SUV'),
    ('Tesla','Model 3','SALOON'), ('Tesla','Model Y','SUV'),
    ('Toyota','Yaris','HATCHBACK'), ('Toyota','Corolla','HATCHBACK'), ('Toyota','RAV4','SUV'),
    ('Vauxhall','Corsa','HATCHBACK'), ('Vauxhall','Astra','HATCHBACK'), ('Vauxhall','Mokka','SUV'),
    ('Volkswagen','Polo','HATCHBACK'), ('Volkswagen','Golf','HATCHBACK'),
    ('Volkswagen','Passat','ESTATE'), ('Volkswagen','T-Roc','SUV'), ('Volkswagen','Tiguan','SUV'),
    ('Volvo','XC40','SUV'), ('Volvo','XC60','SUV')
) AS v(make, model, body)
JOIN vehicle_makes m ON m.name = v.make
ON CONFLICT (make_id, name) DO NOTHING;

INSERT INTO stock_locations (code, name, description) VALUES
    ('FORECOURT-A', 'Forecourt A', 'Main display frontage'),
    ('FORECOURT-B', 'Forecourt B', 'Secondary display'),
    ('WORKSHOP', 'Workshop', 'Inspection and preparation bay'),
    ('OFFSITE', 'Off-site storage', 'Overflow compound')
ON CONFLICT (code) DO NOTHING;
