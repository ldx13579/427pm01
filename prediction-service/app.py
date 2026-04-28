from flask import Flask, request, jsonify
from flask_cors import CORS
import pandas as pd
import numpy as np
from datetime import datetime, timedelta
import logging

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

app = Flask(__name__)
CORS(app)

PROPHET_AVAILABLE = False
try:
    from prophet import Prophet
    PROPHET_AVAILABLE = True
    logger.info("Prophet library is available")
except ImportError:
    logger.warning("Prophet library not installed. Using fallback prediction model.")


class ProphetPredictor:
    def __init__(self):
        self.model = None
    
    def train(self, historical_data):
        if not PROPHET_AVAILABLE:
            return self._fallback_train(historical_data)
        
        try:
            df = pd.DataFrame(historical_data)
            df['ds'] = pd.to_datetime(df['date'])
            df['y'] = pd.to_numeric(df['value'])
            df = df[['ds', 'y']].dropna()
            
            if len(df) < 10:
                logger.warning(f"Insufficient data points: {len(df)}. Using fallback.")
                return self._fallback_train(historical_data)
            
            self.model = Prophet(
                changepoint_prior_scale=0.05,
                seasonality_prior_scale=10.0,
                yearly_seasonality='auto',
                weekly_seasonality=True,
                daily_seasonality=False
            )
            
            self.model.fit(df)
            logger.info(f"Prophet model trained with {len(df)} data points")
            return True
            
        except Exception as e:
            logger.error(f"Error training Prophet model: {e}")
            return self._fallback_train(historical_data)
    
    def predict(self, periods=7):
        if not PROPHET_AVAILABLE or self.model is None:
            return self._fallback_predict(periods)
        
        try:
            future = self.model.make_future_dataframe(periods=periods)
            forecast = self.model.predict(future)
            
            recent_forecast = forecast.tail(periods)
            
            predictions = []
            for _, row in recent_forecast.iterrows():
                predictions.append({
                    'date': row['ds'].strftime('%Y-%m-%d'),
                    'predictedValue': float(row['yhat']),
                    'lowerBound': float(row['yhat_lower']),
                    'upperBound': float(row['yhat_upper']),
                    'confidenceLevel': 0.95
                })
            
            return predictions
            
        except Exception as e:
            logger.error(f"Error making prediction: {e}")
            return self._fallback_predict(periods)
    
    def get_trend_direction(self, predictions):
        if not predictions:
            return 'STABLE'
        
        values = [p['predictedValue'] for p in predictions]
        if len(values) < 2:
            return 'STABLE'
        
        first_half = values[:len(values)//2]
        second_half = values[len(values)//2:]
        
        avg_first = sum(first_half) / len(first_half)
        avg_second = sum(second_half) / len(second_half)
        
        change_pct = (avg_second - avg_first) / avg_first if avg_first > 0 else 0
        
        if change_pct > 0.05:
            return 'UP'
        elif change_pct < -0.05:
            return 'DOWN'
        else:
            return 'STABLE'
    
    def _fallback_train(self, historical_data):
        self._historical_data = historical_data
        logger.info("Using fallback prediction model")
        return True
    
    def _fallback_predict(self, periods=7):
        if not hasattr(self, '_historical_data') or not self._historical_data:
            base_value = 100.0
        else:
            values = [float(d.get('value', 0)) for d in self._historical_data if d.get('value')]
            if values:
                base_value = sum(values) / len(values)
            else:
                base_value = 100.0
        
        predictions = []
        today = datetime.now()
        
        for i in range(1, periods + 1):
            date = today + timedelta(days=i)
            variation = (np.random.random() - 0.5) * 0.15
            predicted = base_value * (1 + variation)
            
            predictions.append({
                'date': date.strftime('%Y-%m-%d'),
                'predictedValue': round(predicted, 4),
                'lowerBound': round(predicted * 0.85, 4),
                'upperBound': round(predicted * 1.15, 4),
                'confidenceLevel': 0.85
            })
        
        return predictions


@app.route('/health', methods=['GET'])
def health_check():
    return jsonify({
        'status': 'healthy',
        'prophetAvailable': PROPHET_AVAILABLE,
        'timestamp': datetime.now().isoformat()
    })


@app.route('/predict', methods=['POST'])
def predict():
    try:
        data = request.get_json()
        
        vegetable_id = data.get('vegetableId')
        vegetable_name = data.get('vegetableName', 'Unknown')
        prediction_type = data.get('predictionType', 'SALES')
        prediction_days = data.get('predictionDays', 7)
        historical_data = data.get('historicalData', [])
        
        logger.info(f"Prediction request: vegetable={vegetable_name}, type={prediction_type}, days={prediction_days}")
        
        if not historical_data or len(historical_data) < 5:
            logger.warning(f"Insufficient historical data: {len(historical_data)} points")
        
        predictor = ProphetPredictor()
        predictor.train(historical_data)
        
        predictions = predictor.predict(periods=prediction_days)
        trend_direction = predictor.get_trend_direction(predictions)
        
        response = {
            'vegetableId': vegetable_id,
            'vegetableName': vegetable_name,
            'predictionType': prediction_type,
            'predictionDate': datetime.now().strftime('%Y-%m-%d'),
            'modelName': 'Prophet' if PROPHET_AVAILABLE else 'SimpleTrendModel',
            'trendDirection': trend_direction,
            'predictions': predictions
        }
        
        return jsonify(response)
        
    except Exception as e:
        logger.error(f"Prediction error: {e}", exc_info=True)
        return jsonify({
            'error': str(e),
            'message': 'Prediction failed'
        }), 500


@app.route('/batch-predict', methods=['POST'])
def batch_predict():
    try:
        data = request.get_json()
        requests = data.get('requests', [])
        
        results = []
        for req in requests:
            vegetable_id = req.get('vegetableId')
            vegetable_name = req.get('vegetableName', 'Unknown')
            prediction_type = req.get('predictionType', 'SALES')
            prediction_days = req.get('predictionDays', 7)
            historical_data = req.get('historicalData', [])
            
            predictor = ProphetPredictor()
            predictor.train(historical_data)
            
            predictions = predictor.predict(periods=prediction_days)
            trend_direction = predictor.get_trend_direction(predictions)
            
            results.append({
                'vegetableId': vegetable_id,
                'vegetableName': vegetable_name,
                'predictionType': prediction_type,
                'predictions': predictions,
                'trendDirection': trend_direction
            })
        
        return jsonify({
            'results': results,
            'count': len(results)
        })
        
    except Exception as e:
        logger.error(f"Batch prediction error: {e}", exc_info=True)
        return jsonify({
            'error': str(e),
            'message': 'Batch prediction failed'
        }), 500


@app.route('/info', methods=['GET'])
def get_info():
    return jsonify({
        'service': 'Vegetable Prediction Service',
        'version': '1.0.0',
        'prophetAvailable': PROPHET_AVAILABLE,
        'supportedPredictionTypes': ['SALES', 'PRICE'],
        'defaultPredictionDays': 7,
        'maxPredictionDays': 30
    })


if __name__ == '__main__':
    logger.info("Starting Vegetable Prediction Service...")
    logger.info(f"Prophet available: {PROPHET_AVAILABLE}")
    app.run(host='0.0.0.0', port=5000, debug=False)
